package com.promptforge.service;

import com.promptforge.ai.OpenAiClient;
import com.promptforge.config.UploadProperties;
import com.promptforge.dto.RagDtos.*;
import com.promptforge.entity.*;
import com.promptforge.exception.ApiException;
import com.promptforge.observability.UsageService;
import com.promptforge.prompt.Jsons;
import com.promptforge.rag.DocumentTextExtractor;
import com.promptforge.rag.TextChunker;
import com.promptforge.rag.VectorStore;
import com.promptforge.repository.*;
import com.promptforge.security.CurrentUser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.*;

@Slf4j
@Service
public class RagService {

    private static final int CHUNK_SIZE = 1200;
    private static final int CHUNK_OVERLAP = 200;
    private static final int EMBED_BATCH = 50;
    private static final int MAX_CHUNKS_PER_DOC = 2000;

    private final DocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;
    private final OpenAiClient openAiClient;
    private final DocumentTextExtractor extractor;
    private final VectorStore vectorStore;
    private final UsageService usageService;
    private final UploadProperties uploadProperties;
    private final CurrentUser currentUser;

    public RagService(DocumentRepository documentRepository, DocumentChunkRepository chunkRepository,
                      OpenAiClient openAiClient, DocumentTextExtractor extractor, VectorStore vectorStore,
                      UsageService usageService, UploadProperties uploadProperties, CurrentUser currentUser) {
        this.documentRepository = documentRepository;
        this.chunkRepository = chunkRepository;
        this.openAiClient = openAiClient;
        this.extractor = extractor;
        this.vectorStore = vectorStore;
        this.usageService = usageService;
        this.uploadProperties = uploadProperties;
        this.currentUser = currentUser;
    }

    @Transactional
    public DocumentResponse upload(MultipartFile file) {
        User user = currentUser.get();
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("File is empty");
        }
        if (file.getSize() > uploadProperties.maxFileSizeBytes()) {
            throw ApiException.badRequest("File exceeds maximum size of "
                    + uploadProperties.maxFileSize() );
        }
        String filename = Optional.ofNullable(file.getOriginalFilename()).orElse("document");
        // Basic filename sanitization: strip path components
        filename = filename.replace('\\', '/');
        filename = filename.substring(filename.lastIndexOf('/') + 1);
        String contentType = Optional.ofNullable(file.getContentType()).orElse("application/octet-stream");

        Document doc = Document.builder()
                .owner(user).filename(filename).contentType(contentType)
                .sizeBytes(file.getSize()).status(Document.Status.PROCESSING).build();
        doc = documentRepository.save(doc);

        try (InputStream in = file.getInputStream()) {
            String text = extractor.extract(filename, contentType, in);
            List<TextChunker.Chunk> chunks = TextChunker.chunk(text, CHUNK_SIZE, CHUNK_OVERLAP);
            if (chunks.size() > MAX_CHUNKS_PER_DOC) {
                chunks = chunks.subList(0, MAX_CHUNKS_PER_DOC);
            }
            if (chunks.isEmpty()) {
                throw ApiException.badRequest("Document produced no chunks");
            }

            List<DocumentChunk> entities = new ArrayList<>();
            for (TextChunker.Chunk c : chunks) {
                entities.add(DocumentChunk.builder()
                        .document(doc).chunkIndex(c.index()).content(c.content())
                        .tokenCount(TextChunker.estimateTokens(c.content())).build());
            }
            chunkRepository.saveAll(entities);

            // Generate embeddings in batches
            generateEmbeddings(doc, entities);

            doc.setStatus(Document.Status.READY);
            documentRepository.save(doc);
            return toResponse(doc, entities.size());
        } catch (ApiException e) {
            doc.setStatus(Document.Status.FAILED);
            doc.setError(e.getMessage());
            documentRepository.save(doc);
            throw e;
        } catch (Exception e) {
            log.error("Document processing failed: {}", e.getMessage(), e);
            doc.setStatus(Document.Status.FAILED);
            doc.setError("Processing failed: " + e.getMessage());
            documentRepository.save(doc);
            throw ApiException.upstream("Document processing failed: " + e.getMessage());
        }
    }

    private void generateEmbeddings(Document doc, List<DocumentChunk> chunks) {
        if (!openAiClient.isConfigured()) {
            log.warn("OPENAI_API_KEY not configured; storing chunks without embeddings");
            return;
        }
        try {
            for (int i = 0; i < chunks.size(); i += EMBED_BATCH) {
                List<DocumentChunk> batch = chunks.subList(i, Math.min(i + EMBED_BATCH, chunks.size()));
                List<String> texts = batch.stream().map(DocumentChunk::getContent).toList();
                OpenAiClient.EmbeddingResult result = openAiClient.embed(texts);
                usageService.record(doc.getOwner(), "RAG", openAiClient.embeddingModel(),
                        result.totalTokens(), null, null, result.latencyMs(), true);
                for (int j = 0; j < batch.size() && j < result.embeddings().size(); j++) {
                    float[] vec = result.embeddings().get(j);
                    List<Float> boxed = new ArrayList<>(vec.length);
                    for (float f : vec) boxed.add(f);
                    String json = Jsons.toJson(boxed);
                    DocumentChunk chunk = batch.get(j);
                    chunk.setEmbeddingJson(json);
                    chunkRepository.save(chunk);
                    vectorStore.storeEmbedding(chunk.getId(), vec);
                }
            }
        } catch (Exception e) {
            log.warn("Embedding generation failed (document kept without embeddings): {}", e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public Page<DocumentResponse> listDocuments(int page, int size) {
        User user = currentUser.get();
        Page<Document> docs = documentRepository.findByOwner(user,
                PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt")));
        Map<UUID, Long> counts = new HashMap<>();
        for (Document d : docs.getContent()) {
            counts.put(d.getId(), chunkRepository.countByDocument(d));
        }
        return docs.map(d -> toResponse(d, counts.getOrDefault(d.getId(), 0L).intValue()));
    }

    @Transactional(readOnly = true)
    public List<ChunkResponse> listChunks(UUID documentId) {
        Document doc = loadDocument(documentId);
        return chunkRepository.findByDocumentOrderByChunkIndex(doc).stream()
                .map(c -> new ChunkResponse(c.getId(), c.getChunkIndex(), c.getContent(), c.getTokenCount()))
                .toList();
    }

    @Transactional
    public void deleteDocument(UUID id) {
        documentRepository.delete(loadDocument(id));
    }

    // ---------- Query ----------

    @Transactional(readOnly = true)
    public QueryResponse query(QueryRequest req) {
        User user = currentUser.get();
        int topK = req.topK() != null ? req.topK() : 5;

        // Embed the question
        OpenAiClient.EmbeddingResult emb = openAiClient.embed(List.of(req.question()));
        float[] qv = emb.embeddings().isEmpty() ? null : emb.embeddings().get(0);
        usageService.record(user, "RAG", openAiClient.embeddingModel(),
                emb.totalTokens(), null, null, emb.latencyMs(), true);
        if (qv == null) {
            throw ApiException.upstream("Embedding model returned no vectors");
        }

        List<VectorStore.SearchHit> hits = null;
        if (vectorStore != null) {
            hits = vectorStore.search(qv, user.getId(), topK, req.documentIds());
        }

        if (hits == null) {
            hits = fallbackSearch(qv, user, topK, req.documentIds());
        }

        if (hits.isEmpty()) {
            return new QueryResponse("No relevant context found in your documents.",
                    List.of(), List.of(), null, "EMPTY");
        }

        // Build grounded prompt
        StringBuilder contextBlock = new StringBuilder();
        List<RetrievedChunk> retrieved = new ArrayList<>();
        List<Citation> citations = new ArrayList<>();
        int idx = 1;
        for (VectorStore.SearchHit h : hits) {
            contextBlock.append("[Source ").append(idx).append(": ")
                    .append(h.filename()).append(" chunk ").append(h.chunkIndex()).append("]\n")
                    .append(h.content()).append("\n\n");
            retrieved.add(new RetrievedChunk(h.chunkId(), h.documentId(), h.filename(),
                    h.chunkIndex(), h.content(), round(h.similarity())));
            citations.add(new Citation(idx, h.documentId(), h.filename(), h.chunkIndex(), round(h.similarity())));
            idx++;
        }

        String system = "You are a precise assistant. Answer the question using ONLY the provided context. " +
                "If the context does not contain the answer, say so. Cite sources inline like [1], [2].";
        String userPrompt = "CONTEXT:\n" + contextBlock + "\nQUESTION: " + req.question();

        long start = System.currentTimeMillis();
        OpenAiClient.ChatResult answer = openAiClient.chat(openAiClient.defaultModel(), system, userPrompt,
                0.2, 1500, false);
        long latency = System.currentTimeMillis() - start;

        usageService.record(user, "RAG", openAiClient.defaultModel(), answer.promptTokens(),
                answer.completionTokens(), null, latency, true);

        return new QueryResponse(answer.content(), retrieved, citations, latency, "OK");
    }

    private List<VectorStore.SearchHit> fallbackSearch(float[] qv, User user, int topK, List<UUID> documentIds) {
        List<DocumentChunk> candidates = new ArrayList<>();
        Map<UUID, String> filenames = new HashMap<>();
        for (Document d : documentRepository.findAll()) {
            if (!d.getOwner().getId().equals(user.getId()) && user.getRole() != User.Role.ADMIN) continue;
            if (documentIds != null && !documentIds.isEmpty() && !documentIds.contains(d.getId())) continue;
            if (d.getStatus() != Document.Status.READY) continue;
            filenames.put(d.getId(), d.getFilename());
            candidates.addAll(chunkRepository.findByDocumentOrderByChunkIndex(d));
        }
        return vectorStore.searchInMemory(qv, user.getId(), topK, documentIds, candidates, filenames);
    }

    private Document loadDocument(UUID id) {
        Document d = documentRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Document not found"));
        User user = currentUser.get();
        if (!d.getOwner().getId().equals(user.getId()) && user.getRole() != User.Role.ADMIN) {
            throw ApiException.forbidden("Access denied");
        }
        return d;
    }

    private DocumentResponse toResponse(Document d, int chunkCount) {
        return new DocumentResponse(d.getId(), d.getFilename(), d.getContentType(), d.getSizeBytes(),
                d.getStatus().name(), d.getError(), chunkCount, d.getCreatedAt());
    }

    private static double round(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}
