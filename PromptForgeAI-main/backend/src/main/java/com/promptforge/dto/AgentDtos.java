package com.promptforge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class AgentDtos {
    private AgentDtos() {}

    public record AgentInfo(String type, String name, String description, boolean requiresApproval) {}

    public record RunRequest(
            @NotBlank @Size(max = 100) String agentType,
            @NotBlank @Size(max = 100000) String task,
            Map<String, Object> input,
            Boolean approve) {}

    public record ExecutionResponse(UUID id, String agentType, String task, String status,
                                    Map<String, Object> input, Map<String, Object> output,
                                    List<Map<String, Object>> trace, String error,
                                    Long durationMs, boolean requiresApproval, Boolean approved,
                                    Instant createdAt) {}
}
