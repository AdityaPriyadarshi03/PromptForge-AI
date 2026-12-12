package com.promptforge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public final class PlaygroundDtos {
    private PlaygroundDtos() {}

    public record ChatRequest(
            @NotBlank @Size(max = 100) String model,
            @Size(max = 50000) String systemPrompt,
            @NotBlank @Size(max = 100000) String userPrompt,
            Double temperature,
            Integer maxTokens,
            Boolean jsonMode,
            Map<String, String> variables,
            Boolean compare) {}

    public record ChatResponse(
            String content, String model, Long latencyMs, Integer promptTokens,
            Integer completionTokens, Double costUsd, UUID executionId,
            Map<String, Object> guardrail) {}

    public record CompareRequest(
            java.util.List<@NotBlank String> models,
            @Size(max = 50000) String systemPrompt,
            @NotBlank @Size(max = 100000) String userPrompt,
            Double temperature,
            Integer maxTokens,
            Map<String, String> variables) {}

    public record CompareResponse(java.util.List<ChatResponse> results) {}

    public record SaveExperimentRequest(
            @NotBlank @Size(max = 255) String name,
            @Size(max = 4000) String description,
            @NotBlank String requestJson,
            @NotBlank String responseJson) {}

    public record ModelResponse(UUID id, String modelName, String displayName, String provider,
                                Double inputCostPer1m, Double outputCostPer1m,
                                Integer maxOutputTokens, boolean supportsJson, boolean enabled) {
        public static ModelResponse from(com.promptforge.entity.Model m) {
            return new ModelResponse(m.getId(), m.getModelName(), m.getDisplayName(), m.getProvider(),
                    m.getInputCostPer1m(), m.getOutputCostPer1m(), m.getMaxOutputTokens(),
                    m.isSupportsJson(), m.isEnabled());
        }
    }

    public record ModelCatalogResponse(java.util.List<ModelResponse> models,
                                       String defaultModel, boolean openAiConfigured) {}

    public record PlaygroundHistoryResponse(UUID id, String model, String output, Long latencyMs,
                                             Integer promptTokens, Integer completionTokens,
                                             Double costUsd, String status, Instant createdAt) {}
}
