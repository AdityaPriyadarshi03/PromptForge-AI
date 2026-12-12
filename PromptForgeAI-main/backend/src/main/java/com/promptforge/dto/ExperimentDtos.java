package com.promptforge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ExperimentDtos {
    private ExperimentDtos() {}

    public record ExperimentRequest(
            @NotBlank @Size(max = 255) String name,
            @Size(max = 4000) String description,
            @NotBlank String type, // MODEL_COMPARE | PROMPT_COMPARE | EVAL_RUN
            Map<String, Object> config) {}

    public record RunCompareRequest(
            List<CompareVariant> variants,
            String input) {}

    public record CompareVariant(
            String label,
            String model,
            UUID promptVersionId,
            String systemPrompt,
            String userPrompt,
            Double temperature,
            Integer maxTokens,
            Map<String, String> variables) {}

    public record ResultResponse(UUID id, String label, String model, String output,
                                 Long latencyMs, Integer promptTokens, Integer completionTokens,
                                 Double costUsd, Map<String, Object> metrics, Instant createdAt) {}

    public record ExperimentResponse(UUID id, String name, String description, String type,
                                     String status, Map<String, Object> config,
                                     List<ResultResponse> results, Instant createdAt, Instant updatedAt) {}

    public record CreateResponse(UUID id, String status) {}
}
