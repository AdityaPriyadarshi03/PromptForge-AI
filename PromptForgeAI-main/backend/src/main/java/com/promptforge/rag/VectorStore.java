package com.promptforge.rag;

import com.promptforge.entity.DocumentChunk;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Stores and searches embeddings. Uses the pgvector `embedding` column via native SQL
 * on PostgreSQL; falls back to cosine similarity over embedding_json (portable,
 * used in tests / non-Postgres environments).
 */
@Slf4j
@Component
public class VectorStore {

    public record SearchHit(UUID chunkId, UUID documentId, String filename, int chunkIndex,
                            String content, double similarity) {}

    private final JdbcTemplate jdbcTemplate;
    private volatile Boolean vectorAvailable = null;

    public VectorStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private boolean vectorAvailable() {
        if (vectorAvailable == null) {
            try {
                jdbcTemplate.queryForObject(
                        "SELECT count(*) FROM information_schema.columns " +
                        "WHERE table_name='document_chunks' AND column_name='embedding'", Integer.class);
                vectorAvailable = true;
            } catch (Exception e) {
                vectorAvailable = false;
            }
        }
        return vectorAvailable;
    }

    public void storeEmbedding(UUID chunkId, float[] vector) {
        if (!vectorAvailable()) return;
        String literal = toVectorLiteral(vector);
        try {
            jdbcTemplate.update("UPDATE document_chunks SET embedding = ?::vector WHERE id = ?",
                    literal, chunkId);
        } catch (Exception e) {
            log.warn("pgvector insert failed, disabling vector column: {}", e.getMessage());
            vectorAvailable = false;
        }
    }

    /**
     * Semantic search restricted to documents owned by the user via pgvector.
     * Returns null when the vector column is unavailable or the query fails,
     * signalling the caller to use the in-memory fallback.
     */
    public List<SearchHit> search(float[] queryVector, UUID ownerId, int topK, List<UUID> documentIds) {
        if (!vectorAvailable()) return null;
        try {
            return searchPgvector(queryVector, ownerId, topK, documentIds);
        } catch (Exception e) {
            log.warn("pgvector search failed, falling back to in-memory cosine: {}", e.getMessage());
            vectorAvailable = false;
            return null;
        }
    }

    private List<SearchHit> searchPgvector(float[] qv, UUID ownerId, int topK, List<UUID> documentIds) {
        StringBuilder sql = new StringBuilder(
                "SELECT c.id, c.document_id, d.filename, c.chunk_index, c.content, " +
                "1 - (c.embedding <=> ?::vector) AS similarity " +
                "FROM document_chunks c JOIN documents d ON c.document_id = d.id " +
                "WHERE d.owner_id = ? AND c.embedding IS NOT NULL ");
        List<Object> params = new ArrayList<>(List.of(toVectorLiteral(qv), ownerId));
        if (documentIds != null && !documentIds.isEmpty()) {
            sql.append("AND c.document_id IN (")
               .append(String.join(",", Collections.nCopies(documentIds.size(), "?")))
               .append(") ");
            params.addAll(documentIds);
        }
        sql.append("ORDER BY c.embedding <=> ?::vector LIMIT ?");
        params.add(toVectorLiteral(qv));
        params.add(topK);

        return jdbcTemplate.query(sql.toString(),
                (rs, i) -> new SearchHit(
                        UUID.fromString(rs.getString("id")),
                        UUID.fromString(rs.getString("document_id")),
                        rs.getString("filename"),
                        rs.getInt("chunk_index"),
                        rs.getString("content"),
                        rs.getDouble("similarity")),
                params.toArray());
    }

    /** Portable fallback: cosine similarity over stored JSON embeddings. */
    public List<SearchHit> searchInMemory(float[] qv, UUID ownerId, int topK, List<UUID> documentIds,
                                          List<DocumentChunk> candidates, Map<UUID, String> filenames) {
        List<SearchHit> hits = new ArrayList<>();
        for (DocumentChunk c : candidates) {
            if (documentIds != null && !documentIds.isEmpty()
                    && !documentIds.contains(c.getDocument().getId())) continue;
            float[] ev = parseEmbedding(c.getEmbeddingJson());
            if (ev == null) continue;
            double sim = cosine(qv, ev);
            hits.add(new SearchHit(c.getId(), c.getDocument().getId(),
                    filenames.getOrDefault(c.getDocument().getId(), "unknown"),
                    c.getChunkIndex(), c.getContent(), sim));
        }
        hits.sort(Comparator.comparingDouble(SearchHit::similarity).reversed());
        return hits.stream().limit(topK).toList();
    }

    public static double cosine(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length || a.length == 0) return 0;
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        double denom = Math.sqrt(na) * Math.sqrt(nb);
        return denom == 0 ? 0 : dot / denom;
    }

    static float[] parseEmbedding(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            com.fasterxml.jackson.databind.JsonNode node =
                    new com.fasterxml.jackson.databind.ObjectMapper().readTree(json);
            if (!node.isArray()) return null;
            float[] out = new float[node.size()];
            for (int i = 0; i < node.size(); i++) out[i] = (float) node.get(i).asDouble();
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    static String toVectorLiteral(float[] v) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < v.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(v[i]);
        }
        return sb.append(']').toString();
    }
}
