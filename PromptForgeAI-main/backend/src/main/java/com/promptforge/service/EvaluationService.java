package com.promptforge.service;

import com.promptforge.ai.OpenAiClient;
import com.promptforge.dto.EvaluationDtos.*;
import com.promptforge.entity.*;
import com.promptforge.evaluation.HeuristicMetrics;
import com.promptforge.evaluation.HeuristicMetrics.MetricScore;
import com.promptforge.evaluation.LlmJudge;
import com.promptforge.exception.ApiException;
import com.promptforge.observability.UsageService;
import com.promptforge.prompt.Jsons;
import com.promptforge.prompt.PromptRenderer;
import com.promptforge.repository.*;
import com.promptforge.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class EvaluationService {

    private static final int MAX_CASES_PER_RUN = 200;
    private static final List<String> DEFAULT_METRICS = List.of(
            "answer_relevance", "faithfulness", "context_relevance",
            "completeness", "hallucination_risk", "json_validity");

    private final EvaluationDatasetRepository datasetRepository;
    private final EvaluationCaseRepository caseRepository;
    private final EvaluationRunRepository runRepository;
    private final EvaluationScoreRepository scoreRepository;
    private final PromptRepository promptRepository;
    private final PromptVersionRepository versionRepository;
    private final ModelService modelService;
    private final OpenAiClient openAiClient;
    private final LlmJudge llmJudge;
    private final UsageService usageService;
    private final CurrentUser currentUser;

    public EvaluationService(EvaluationDatasetRepository datasetRepository,
                             EvaluationCaseRepository caseRepository,
                             EvaluationRunRepository runRepository,
                             EvaluationScoreRepository scoreRepository,
                             PromptRepository promptRepository,
                             PromptVersionRepository versionRepository,
                             ModelService modelService, OpenAiClient openAiClient,
                             LlmJudge llmJudge, UsageService usageService, CurrentUser currentUser) {
        this.datasetRepository = datasetRepository;
        this.caseRepository = caseRepository;
        this.runRepository = runRepository;
        this.scoreRepository = scoreRepository;
        this.promptRepository = promptRepository;
        this.versionRepository = versionRepository;
        this.modelService = modelService;
        this.openAiClient = openAiClient;
        this.llmJudge = llmJudge;
        this.usageService = usageService;
        this.currentUser = currentUser;
    }

    // ---------- Datasets ----------

    @Transactional
    public DatasetResponse createDataset(DatasetRequest req) {
        EvaluationDataset d = datasetRepository.save(EvaluationDataset.builder()
                .owner(currentUser.get()).name(req.name()).description(req.description()).build());
        return new DatasetResponse(d.getId(), d.getName(), d.getDescription(), 0, d.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public List<DatasetResponse> listDatasets() {
        User owner = currentUser.get();
        return datasetRepository.findAll().stream()
                .filter(d -> d.getOwner().getId().equals(owner.getId()) || owner.getRole() == User.Role.ADMIN)
                .map(d -> new DatasetResponse(d.getId(), d.getName(), d.getDescription(),
                        caseRepository.countByDataset(d), d.getCreatedAt()))
                .toList();
    }

    @Transactional
    public DatasetResponse deleteDataset(UUID id) {
        EvaluationDataset d = loadDataset(id);
        datasetRepository.delete(d);
        return null;
    }

    @Transactional
    public CaseResponse addCase(UUID datasetId, CaseRequest req) {
        EvaluationDataset d = loadDataset(datasetId);
        EvaluationCase c = caseRepository.save(EvaluationCase.builder()
                .dataset(d).input(req.input()).expectedOutput(req.expectedOutput())
                .context(req.context()).metadata(Jsons.toJson(req.metadata())).build());
        return toCaseResponse(c);
    }

    @Transactional
    public List<CaseResponse> addCasesBulk(UUID datasetId, List<CaseRequest> cases) {
        return cases.stream().map(c -> addCase(datasetId, c)).toList();
    }

    @Transactional(readOnly = true)
    public List<CaseResponse> listCases(UUID datasetId) {
        EvaluationDataset d = loadDataset(datasetId);
        return caseRepository.findByDataset(d).stream().map(this::toCaseResponse).toList();
    }

    @Transactional
    public void deleteCase(UUID datasetId, UUID caseId) {
        EvaluationDataset d = loadDataset(datasetId);
        EvaluationCase c = caseRepository.findById(caseId)
                .filter(ec -> ec.getDataset().getId().equals(d.getId()))
                .orElseThrow(() -> ApiException.notFound("Case not found"));
        caseRepository.delete(c);
    }

    // ---------- Runs ----------

    @Transactional
    public RunResponse runEvaluation(RunRequest req) {
        User user = currentUser.get();
        EvaluationDataset dataset = req.datasetId() != null ? loadDataset(req.datasetId()) : null;
        List<EvaluationCase> cases;
        if (dataset != null) {
            cases = caseRepository.findByDataset(dataset);
            if (cases.isEmpty()) throw ApiException.badRequest("Dataset has no cases");
            if (cases.size() > MAX_CASES_PER_RUN) {
                throw ApiException.badRequest("Dataset exceeds max " + MAX_CASES_PER_RUN + " cases per run");
            }
        } else {
            throw ApiException.badRequest("datasetId is required");
        }

        Model model = modelService.requireModel(req.model());
        Prompt prompt = null;
        PromptVersion version = null;
        if (req.promptId() != null) {
            final Prompt loadedPrompt = promptRepository.findById(req.promptId())
                    .filter(p -> p.getOwner().getId().equals(user.getId()) || user.getRole() == User.Role.ADMIN)
                    .orElseThrow(() -> ApiException.notFound("Prompt not found"));
            prompt = loadedPrompt;
            version = req.promptVersionId() != null
                    ? versionRepository.findById(req.promptVersionId())
                        .filter(v -> v.getPrompt().getId().equals(loadedPrompt.getId()))
                        .orElseThrow(() -> ApiException.notFound("Prompt version not found"))
                    : versionRepository.findByPromptOrderByVersionNoDesc(loadedPrompt).stream().findFirst()
                        .orElseThrow(() -> ApiException.notFound("Prompt has no versions"));
        }

        Set<String> metrics = req.metrics() != null && !req.metrics().isEmpty()
                ? new LinkedHashSet<>(req.metrics()) : new LinkedHashSet<>(DEFAULT_METRICS);

        EvaluationRun run = runRepository.save(EvaluationRun.builder()
                .dataset(dataset).owner(user).model(req.model()).prompt(prompt)
                .status(EvaluationRun.Status.RUNNING)
                .config(Jsons.toJson(Map.of(
                        "metrics", metrics,
                        "temperature", req.temperature() != null ? req.temperature() : "",
                        "maxTokens", req.maxTokens() != null ? req.maxTokens() : "",
                        "useJudge", Boolean.TRUE.equals(req.useJudge()),
                        "systemPrompt", req.systemPrompt() != null ? req.systemPrompt() : "",
                        "userPrompt", req.userPrompt() != null ? req.userPrompt() : "")))
                .startedAt(Instant.now())
                .build());

        Map<String, List<Double>> metricValues = new LinkedHashMap<>();
        List<CaseResult> caseResults = new ArrayList<>();
        int completed = 0;
        try {
            for (EvaluationCase evalCase : cases) {
                CaseResult cr = evaluateCase(run, evalCase, req, prompt, version, metrics, model, user,
                        metricValues);
                caseResults.add(cr);
                completed++;
            }
            run.setStatus(EvaluationRun.Status.COMPLETED);
        } catch (Exception e) {
            run.setStatus(EvaluationRun.Status.FAILED);
            run.setSummary(Jsons.toJson(Map.of("error", String.valueOf(e.getMessage()),
                    "completedCases", completed)));
            run.setFinishedAt(Instant.now());
            runRepository.save(run);
            throw e instanceof ApiException ae ? ae : ApiException.upstream("Evaluation failed: " + e.getMessage());
        }

        Map<String, Double> summary = new LinkedHashMap<>();
        metricValues.forEach((k, v) -> {
            double avg = v.stream().mapToDouble(Double::doubleValue).average().orElse(0);
            summary.put(k, Math.round(avg * 1000.0) / 1000.0);
        });
        summary.put("caseCount", (double) cases.size());
        run.setSummary(Jsons.toJson(summary));
        run.setFinishedAt(Instant.now());
        runRepository.save(run);
        return toRunResponse(run, summary, cases.size());
    }

    private CaseResult evaluateCase(EvaluationRun run, EvaluationCase evalCase, RunRequest req,
                                    Prompt prompt, PromptVersion version, Set<String> metrics,
                                    Model model, User user,
                                    Map<String, List<Double>> metricValues) {
        String systemPrompt = req.systemPrompt();
        String userTemplate = req.userPrompt();
        if (version != null) {
            systemPrompt = version.getSystemPrompt();
            userTemplate = version.getUserPrompt();
        }
        Map<String, String> vars = new HashMap<>();
        vars.put("input", evalCase.getInput());
        vars.put("question", evalCase.getInput());
        if (evalCase.getContext() != null) vars.put("context", evalCase.getContext());
        if (evalCase.getExpectedOutput() != null) vars.put("expected_output", evalCase.getExpectedOutput());

        String userPrompt = userTemplate != null && !userTemplate.isBlank()
                ? PromptRenderer.render(userTemplate, vars)
                : evalCase.getInput();
        String system = systemPrompt != null ? PromptRenderer.render(systemPrompt, vars) : null;

        OpenAiClient.ChatResult llm = openAiClient.chat(req.model(), system, userPrompt,
                req.temperature(), req.maxTokens(), false);
        String answer = llm.content() == null ? "" : llm.content();

        Double cost = UsageService.estimateCost(model, llm.promptTokens(), llm.completionTokens());
        usageService.record(user, "EVAL", req.model(), llm.promptTokens(), llm.completionTokens(),
                cost, llm.latencyMs(), true);

        Map<String, Double> scores = new LinkedHashMap<>();
        String judgeExplanation = null;

        for (String metric : metrics) {
            MetricScore ms = computeMetric(metric, evalCase, answer, llm);
            if (ms != null && ms.score() >= 0) {
                scores.put(metric, ms.score());
                saveScore(run, evalCase, metric, ms.score(), ms.explanation(), false);
            }
        }
        // Informational metrics always recorded
        saveScore(run, evalCase, "latency_ms", (double) llm.latencyMs(),
                "Response latency in ms (informational)", false);
        int totalTokens = (llm.promptTokens() == null ? 0 : llm.promptTokens())
                + (llm.completionTokens() == null ? 0 : llm.completionTokens());
        saveScore(run, evalCase, "total_tokens", (double) totalTokens,
                "Total tokens consumed (informational)", false);

        if (Boolean.TRUE.equals(req.useJudge())) {
            Map<String, String> criteria = new LinkedHashMap<>();
            for (String m : metrics) {
                criteria.put(m, defaultCriterion(m));
            }
            try {
                List<LlmJudge.JudgeScore> judgeScores = llmJudge.judge(req.model(),
                        evalCase.getInput(), evalCase.getContext(), evalCase.getExpectedOutput(),
                        answer, criteria);
                for (LlmJudge.JudgeScore js : judgeScores) {
                    scores.put("judge_" + js.metric(), js.score());
                    saveScore(run, evalCase, "judge_" + js.metric(), js.score(), js.explanation(), false);
                }
                judgeExplanation = judgeScores.isEmpty() ? null : judgeScores.get(0).explanation();
            } catch (Exception e) {
                judgeExplanation = "Judge unavailable: " + e.getMessage();
            }
        }

        for (Map.Entry<String, Double> e : scores.entrySet()) {
            if (!e.getKey().equals("latency_ms") && !e.getKey().equals("total_tokens")) {
                metricValues.computeIfAbsent(stripJudge(e.getKey()), k -> new ArrayList<>()).add(e.getValue());
            }
        }

        return new CaseResult(evalCase.getId(), evalCase.getInput(), answer, scores, judgeExplanation);
    }

    private String stripJudge(String metric) {
        return metric.startsWith("judge_") ? metric.substring(6) : metric;
    }

    private MetricScore computeMetric(String metric, EvaluationCase evalCase, String answer,
                                      OpenAiClient.ChatResult llm) {
        return switch (metric) {
            case "answer_relevance" -> HeuristicMetrics.answerRelevance(evalCase.getInput(), answer);
            case "faithfulness" -> HeuristicMetrics.faithfulness(evalCase.getContext(), answer);
            case "context_relevance" -> HeuristicMetrics.contextRelevance(evalCase.getInput(), evalCase.getContext());
            case "completeness" -> HeuristicMetrics.completeness(evalCase.getExpectedOutput(), answer);
            case "hallucination_risk" -> HeuristicMetrics.hallucinationRisk(evalCase.getContext(), answer);
            case "json_validity" -> HeuristicMetrics.jsonValidity(answer);
            case "consistency" -> new MetricScore(-1, "Consistency requires repeated runs; not evaluated per-case");
            default -> null;
        };
    }

    private void saveScore(EvaluationRun run, EvaluationCase evalCase, String metric,
                           double score, String explanation, boolean groundTruth) {
        scoreRepository.save(EvaluationScore.builder()
                .run(run).evalCase(evalCase).metric(metric).score(score)
                .explanation(explanation).groundTruth(groundTruth).build());
    }

    private String defaultCriterion(String metric) {
        return switch (metric) {
            case "answer_relevance" -> "How well does the answer address the question?";
            case "faithfulness" -> "Is the answer grounded in the provided context without fabrication?";
            case "context_relevance" -> "Is the retrieved context relevant to the question?";
            case "completeness" -> "Does the answer fully address all parts of the question?";
            case "hallucination_risk" -> "Rate the risk that the answer contains unsupported claims (higher = riskier).";
            case "json_validity" -> "Is the output valid, parseable JSON?";
            default -> "Overall quality of the answer.";
        };
    }

    // ---------- Queries ----------

    @Transactional(readOnly = true)
    public List<RunResponse> listRuns() {
        User owner = currentUser.get();
        return runRepository.findAll().stream()
                .filter(r -> r.getOwner().getId().equals(owner.getId()) || owner.getRole() == User.Role.ADMIN)
                .sorted(Comparator.comparing(EvaluationRun::getCreatedAt).reversed())
                .limit(100)
                .map(r -> toRunResponse(r, toDoubleMap(Jsons.toMap(r.getSummary())), 0))
                .toList();
    }

    @Transactional(readOnly = true)
    public RunDetail getRun(UUID id) {
        EvaluationRun run = loadRun(id);
        List<ScoreResponse> scores = scoreRepository.findByRun(run).stream()
                .map(s -> new ScoreResponse(s.getId(),
                        s.getEvalCase() != null ? s.getEvalCase().getId() : null,
                        s.getMetric(), s.getScore(), s.getExplanation(), s.isGroundTruth()))
                .toList();
        Map<String, Double> summary = Jsons.toMap(run.getSummary()) == null ? Map.of()
                : Jsons.toMap(run.getSummary()).entrySet().stream()
                    .filter(e -> e.getValue() instanceof Number)
                    .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey,
                            e -> ((Number) e.getValue()).doubleValue()));
        // Reconstruct per-case results from scores grouped by case
        Map<UUID, Map<String, Object>> byCase = new LinkedHashMap<>();
        for (EvaluationScore s : scoreRepository.findByRun(run)) {
            if (s.getEvalCase() == null) continue;
            UUID cid = s.getEvalCase().getId();
            byCase.computeIfAbsent(cid, k -> new LinkedHashMap<>());
            byCase.get(cid).put(s.getMetric(), s.getScore());
            byCase.get(cid).put("input", s.getEvalCase().getInput());
        }
        List<CaseResult> caseResults = byCase.entrySet().stream()
                .map(e -> {
                    Map<String, Double> sc = new LinkedHashMap<>();
                    Map<String, Object> raw = e.getValue();
                    raw.forEach((k, v) -> { if (v instanceof Number n) sc.put(k, n.doubleValue()); });
                    return new CaseResult(e.getKey(),
                            raw.get("input") != null ? raw.get("input").toString() : null,
                            null, sc, null);
                }).toList();
        Map<String, Object> config = Jsons.toMap(run.getConfig());
        return new RunDetail(run.getId(), run.getModel(), run.getStatus().name(), config, summary,
                scores, caseResults, run.getCreatedAt());
    }

    private EvaluationDataset loadDataset(UUID id) {
        EvaluationDataset d = datasetRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Dataset not found"));
        User user = currentUser.get();
        if (!d.getOwner().getId().equals(user.getId()) && user.getRole() != User.Role.ADMIN) {
            throw ApiException.forbidden("Access denied");
        }
        return d;
    }

    private EvaluationRun loadRun(UUID id) {
        EvaluationRun r = runRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Evaluation run not found"));
        User user = currentUser.get();
        if (!r.getOwner().getId().equals(user.getId()) && user.getRole() != User.Role.ADMIN) {
            throw ApiException.forbidden("Access denied");
        }
        return r;
    }

    private CaseResponse toCaseResponse(EvaluationCase c) {
        return new CaseResponse(c.getId(), c.getDataset().getId(), c.getInput(),
                c.getExpectedOutput(), c.getContext(), Jsons.toMap(c.getMetadata()), c.getCreatedAt());
    }

    private static Map<String, Double> toDoubleMap(Map<String, Object> raw) {
        if (raw == null) return Map.of();
        Map<String, Double> out = new LinkedHashMap<>();
        raw.forEach((k, v) -> { if (v instanceof Number n) out.put(k, n.doubleValue()); });
        return out;
    }

    private RunResponse toRunResponse(EvaluationRun r, Map<String, Double> summary, int caseCount) {
        return new RunResponse(r.getId(), r.getDataset() != null ? r.getDataset().getId() : null,
                r.getModel(), r.getStatus().name(), summary, caseCount,
                r.getStartedAt(), r.getFinishedAt(), r.getCreatedAt());
    }
}
