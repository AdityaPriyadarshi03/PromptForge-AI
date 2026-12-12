package com.promptforge.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class RagDtos {
    private RagDtos() {}

    public record DocumentResponse(UUID id, String filename, String contentType, long sizeBytes,
                                   String status, String error, int chunkCount, Instant createdAt) {}

    public record ChunkResponse(UUID id, int chunkIndex, String content, Integer tokenCount) {}

    public record QueryRequest(
            @NotBlank @Size(max = 10000) String question,
            @Min(1) @Max(20) Integer topK,
            List<UUID> documentIds) {}

    public record RetrievedChunk(UUID chunkId, UUID documentId, String filename, int chunkIndex,
                                 String content, double similarity) {}

    public record Citation(int index, UUID documentId, String filename, int chunkIndex,
                           double similarity) {}

    public record QueryResponse(String answer, List<RetrievedChunk> context, List<Citation> citations,
                                Long latencyMs, String status) {}
}
