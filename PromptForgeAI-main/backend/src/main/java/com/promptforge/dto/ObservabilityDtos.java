package com.promptforge.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ObservabilityDtos {
    private ObservabilityDtos() {}

    public record OverviewResponse(
            long totalRequests, long successRequests, long failedRequests,
            double avgLatencyMs, long totalTokens, long promptTokens, long completionTokens,
            double totalCostUsd, List<ModelUsage> modelUsage, List<SourceUsage> sourceUsage,
            List<ScoreTrend> scoreTrends, List<RecentError> recentErrors,
            List<AgentStatus> agentStatus) {}

    public record ModelUsage(String model, long requests, double costUsd) {}

    public record SourceUsage(String source, long requests) {}

    public record ScoreTrend(String date, String metric, double avgScore) {}

    public record RecentError(String source, String model, String status, Instant createdAt) {}

    public record AgentStatus(String status, long count) {}

    public record UsageRecordResponse(UUID id, String source, String model,
                                      Integer promptTokens, Integer completionTokens,
                                      Integer totalTokens, Double costUsd, Long latencyMs,
                                      String status, Instant createdAt) {}

    public record GuardrailEventResponse(UUID id, String source, String checkType,
                                         String severity, String decision, String details,
                                         Instant createdAt) {}

    public record PaginatedResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
        public static <T> PaginatedResponse<T> of(org.springframework.data.domain.Page<T> p) {
            return new PaginatedResponse<>(p.getContent(), p.getNumber(), p.getSize(),
                    p.getTotalElements(), p.getTotalPages());
        }
    }

    public record TimeSeriesPoint(String bucket, double value) {}

    public record DashboardCharts(Map<String, List<TimeSeriesPoint>> series) {}
}
