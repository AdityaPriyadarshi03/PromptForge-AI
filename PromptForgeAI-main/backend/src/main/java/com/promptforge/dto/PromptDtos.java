package com.promptforge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class PromptDtos {
    private PromptDtos() {}

    public record PromptRequest(
            @NotBlank @Size(max = 255) String name,
            @Size(max = 4000) String description,
            @Size(max = 100) String category,
            @Size(max = 1000) String tags) {}

    public record PromptVersionRequest(
            @Size(max = 50000) String systemPrompt,
            @NotBlank @Size(max = 50000) String userPrompt,
            List<@NotBlank @Size(max = 100) String> variables,
            @Size(max = 100) String model,
            Double temperature,
            Integer maxTokens,
            @Size(max = 2000) String notes) {}

    public record PromptVersionResponse(
            UUID id, UUID promptId, int versionNo, String systemPrompt, String userPrompt,
            List<String> variables, String model, Double temperature, Integer maxTokens,
            String notes, Instant createdAt) {}

    public record PromptResponse(
            UUID id, String name, String description, String category, String tags,
            int versionCount, PromptVersionResponse latestVersion, Instant createdAt, Instant updatedAt) {}

    public record ExecuteRequest(
            UUID promptId,
            UUID versionId,
            @Size(max = 50000) String systemPrompt,
            @Size(max = 50000) String userPrompt,
            @Size(max = 100) String model,
            Double temperature,
            Integer maxTokens,
            java.util.Map<String, String> variables) {}

    public record ExecutionResponse(
            UUID id, UUID promptId, UUID versionId, String model, String output,
            Long latencyMs, Integer promptTokens, Integer completionTokens,
            String status, String error, Instant createdAt) {}

    public record PreviewRequest(String systemPrompt, String userPrompt,
                                 java.util.Map<String, String> variables) {}

    public record PreviewResponse(String systemPrompt, String userPrompt,
                                  java.util.Set<String> variables, String renderedSystem,
                                  String renderedUser, List<String> missingVariables) {}
}
