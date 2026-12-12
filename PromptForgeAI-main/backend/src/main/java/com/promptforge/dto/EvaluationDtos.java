package com.promptforge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class EvaluationDtos {
    private EvaluationDtos() {}

    public record DatasetRequest(
            @NotBlank @Size(max = 255) String name,
            @Size(max = 4000) String description) {}

    public record DatasetResponse(UUID id, String name, String description, long caseCount,
                                  Instant createdAt) {}

    public record CaseRequest(
            @NotBlank @Size(max = 100000) String input,
            @Size(max = 100000) String expectedOutput,
            @Size(max = 100000) String context,
            Map<String, Object> metadata) {}

    public record CaseResponse(UUID id, UUID datasetId, String input, String expectedOutput,
                               String context, Map<String, Object> metadata, Instant createdAt) {}

    public record RunRequest(
            UUID datasetId,
            @NotBlank @Size(max = 100) String model,
            UUID promptId,
            UUID promptVersionId,
            @Size(max = 100000) String systemPrompt,
            @Size(max = 100000) String userPrompt,
            Double temperature,
            Integer maxTokens,
            List<String> metrics,
            Boolean useJudge) {}

    public record ScoreResponse(UUID id, UUID caseId, String metric, Double score,
                                String explanation, boolean groundTruth) {}

    public record CaseResult(UUID caseId, String input, String actualOutput,
                             Map<String, Double> scores, String judgeExplanation) {}

    public record RunResponse(UUID id, UUID datasetId, String model, String status,
                              Map<String, Double> summaryScores, int caseCount,
                              Instant startedAt, Instant finishedAt, Instant createdAt) {}

    public record RunDetail(UUID id, String model, String status, Map<String, Object> config,
                            Map<String, Double> summaryScores, List<ScoreResponse> scores,
                            List<CaseResult> caseResults, Instant createdAt) {}
}
