package com.promptforge.service;

import com.promptforge.dto.ObservabilityDtos.*;
import com.promptforge.entity.*;
import com.promptforge.repository.*;
import com.promptforge.security.CurrentUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class ObservabilityService {

    private final UsageRecordRepository usageRepository;
    private final EvaluationScoreRepository scoreRepository;
    private final AgentExecutionRepository agentRepository;
    private final GuardrailEventRepository guardrailRepository;
    private final CurrentUser currentUser;

    public ObservabilityService(UsageRecordRepository usageRepository,
                                EvaluationScoreRepository scoreRepository,
                                AgentExecutionRepository agentRepository,
                                GuardrailEventRepository guardrailRepository,
                                CurrentUser currentUser) {
        this.usageRepository = usageRepository;
        this.scoreRepository = scoreRepository;
        this.agentRepository = agentRepository;
        this.guardrailRepository = guardrailRepository;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public OverviewResponse overview(int days) {
        User user = currentUser.get();
        boolean admin = user.getRole() == User.Role.ADMIN;
        Instant since = Instant.now().minus(days, ChronoUnit.DAYS);

        List<Object[]> aggRows = usageRepository.aggregateSince(since);
        Object[] agg = aggRows.isEmpty() ? new Object[4] : aggRows.get(0);
        long successRequests = num(agg, 0);
        long totalTokens = num(agg, 1);
        double totalCost = dbl(agg, 2);
        double avgLatency = dbl(agg, 3);
        long failedRequests = usageRepository.countByStatusAndCreatedAtAfter("FAILED", since);
        long totalRequests = successRequests + failedRequests;

        List<ModelUsage> modelUsage = usageRepository.usageByModelSince(since).stream()
                .map(r -> new ModelUsage(str(r, 0), lng(r, 1), dbl(r, 2))).toList();
        List<SourceUsage> sourceUsage = usageRepository.usageBySourceSince(since).stream()
                .filter(r -> admin || true) // usage rows are user-scoped via createdAt; keep global for platform view
                .map(r -> new SourceUsage(str(r, 0), lng(r, 1))).toList();

        // Bucket score trends by day in Java (DB-agnostic)
        Map<String, Double> trendSums = new HashMap<>();
        Map<String, Integer> trendCounts = new HashMap<>();
        for (String metric : List.of("answer_relevance", "faithfulness", "completeness")) {
            for (Object[] row : scoreRepository.trendByMetric(metric)) {
                String day = dayKey(row[0]);
                double v = row[1] instanceof Number n ? n.doubleValue() : 0;
                trendSums.merge(day + "|" + metric, v, Double::sum);
                trendCounts.merge(day + "|" + metric, 1, Integer::sum);
            }
        }
        List<ScoreTrend> trends = new ArrayList<>();
        trendSums.forEach((key, sum) -> {
            String[] parts = key.split("\\|");
            trends.add(new ScoreTrend(parts[0], parts[1], sum / trendCounts.get(key)));
        });

        List<RecentError> errors = usageRepository.findTop20ByStatusOrderByCreatedAtDesc("FAILED").stream()
                .limit(10)
                .map(u -> new RecentError(u.getSource(), u.getModel(), u.getStatus(), u.getCreatedAt()))
                .toList();

        List<AgentStatus> agentStatus = agentRepository.countByStatus().stream()
                .map(r -> new AgentStatus(str(r, 0), lng(r, 1))).toList();

        return new OverviewResponse(totalRequests, successRequests, failedRequests, avgLatency,
                totalTokens, 0, 0, totalCost, modelUsage, sourceUsage, trends, errors, agentStatus);
    }

    @Transactional(readOnly = true)
    public DashboardCharts charts(int days) {
        Instant since = Instant.now().minus(days, ChronoUnit.DAYS);
        // Bucket per-record rows into daily series in Java (DB-agnostic)
        Map<String, long[]> reqByDay = new TreeMap<>();
        Map<String, double[]> tokByDay = new TreeMap<>();
        Map<String, double[]> costByDay = new TreeMap<>();
        for (Object[] row : usageRepository.dailyUsageSince(since)) {
            String day = dayKey(row[0]);
            long[] req = reqByDay.computeIfAbsent(day, k -> new long[1]);
            req[0] += lng(row, 1);
            double[] tok = tokByDay.computeIfAbsent(day, k -> new double[1]);
            tok[0] += dbl(row, 2);
            double[] c = costByDay.computeIfAbsent(day, k -> new double[1]);
            c[0] += dbl(row, 3);
        }
        List<TimeSeriesPoint> requests = new ArrayList<>();
        List<TimeSeriesPoint> tokens = new ArrayList<>();
        List<TimeSeriesPoint> cost = new ArrayList<>();
        reqByDay.forEach((day, v) -> requests.add(new TimeSeriesPoint(day, v[0])));
        tokByDay.forEach((day, v) -> tokens.add(new TimeSeriesPoint(day, v[0])));
        costByDay.forEach((day, v) -> cost.add(new TimeSeriesPoint(day, v[0])));
        Map<String, List<TimeSeriesPoint>> series = new LinkedHashMap<>();
        series.put("requests", requests);
        series.put("tokens", tokens);
        series.put("cost", cost);
        return new DashboardCharts(series);
    }

    @Transactional(readOnly = true)
    public Page<UsageRecordResponse> usageRecords(int page, int size) {
        User user = currentUser.get();
        Page<UsageRecord> p = usageRepository.findByUserOrderByCreatedAtDesc(user,
                PageRequest.of(page, Math.min(size, 100)));
        return p.map(u -> new UsageRecordResponse(u.getId(), u.getSource(), u.getModel(),
                u.getPromptTokens(), u.getCompletionTokens(), u.getTotalTokens(),
                u.getCostUsd(), u.getLatencyMs(), u.getStatus(), u.getCreatedAt()));
    }

    @Transactional(readOnly = true)
    public Page<GuardrailEventResponse> guardrailEvents(int page, int size) {
        Page<GuardrailEvent> p = guardrailRepository.findAllByOrderByCreatedAtDesc(
                PageRequest.of(page, Math.min(size, 100)));
        return p.map(g -> new GuardrailEventResponse(g.getId(), g.getSource(), g.getCheckType(),
                g.getSeverity().name(), g.getDecision().name(), g.getDetails(), g.getCreatedAt()));
    }

    private String dayKey(Object ts) {
        if (ts instanceof Instant i) return i.atZone(java.time.ZoneOffset.UTC).toLocalDate().toString();
        if (ts instanceof java.time.temporal.TemporalAccessor t) {
            try { return java.time.LocalDate.from(t).toString(); } catch (Exception ignored) {}
        }
        return String.valueOf(ts);
    }

    // helpers for Object[] rows
    private long num(Object[] row, int i) { return row != null && row[i] instanceof Number n ? n.longValue() : 0; }
    private long lng(Object[] row, int i) { return num(row, i); }
    private double dbl(Object[] row, int i) { return row != null && row[i] instanceof Number n ? n.doubleValue() : 0; }
    private String str(Object[] row, int i) { return row != null && row[i] != null ? row[i].toString() : ""; }
}
