package com.promptforge.service;

import com.promptforge.ai.OpenAiClient;
import com.promptforge.dto.PlaygroundDtos.*;
import com.promptforge.entity.*;
import com.promptforge.exception.ApiException;
import com.promptforge.guardrail.GuardrailResult;
import com.promptforge.guardrail.GuardrailService;
import com.promptforge.observability.UsageService;
import com.promptforge.prompt.Jsons;
import com.promptforge.prompt.PromptRenderer;
import com.promptforge.repository.*;
import com.promptforge.security.CurrentUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class PlaygroundService {

    private final OpenAiClient openAiClient;
    private final ModelService modelService;
    private final PromptExecutionRepository executionRepository;
    private final GuardrailService guardrailService;
    private final UsageService usageService;
    private final ExperimentRepository experimentRepository;
    private final ExperimentResultRepository experimentResultRepository;
    private final CurrentUser currentUser;

    public PlaygroundService(OpenAiClient openAiClient, ModelService modelService,
                             PromptExecutionRepository executionRepository,
                             GuardrailService guardrailService, UsageService usageService,
                             ExperimentRepository experimentRepository,
                             ExperimentResultRepository experimentResultRepository,
                             CurrentUser currentUser) {
        this.openAiClient = openAiClient;
        this.modelService = modelService;
        this.executionRepository = executionRepository;
        this.guardrailService = guardrailService;
        this.usageService = usageService;
        this.experimentRepository = experimentRepository;
        this.experimentResultRepository = experimentResultRepository;
        this.currentUser = currentUser;
    }

    @Transactional
    public ChatResponse chat(ChatRequest req) {
        User user = currentUser.get();
        String renderedUser = PromptRenderer.render(req.userPrompt(), req.variables());
        String renderedSystem = PromptRenderer.render(req.systemPrompt(), req.variables());

        GuardrailResult check = guardrailService.checkInput(user, "PLAYGROUND", renderedUser);
        Map<String, Object> guardrailInfo = guardrailMeta(check);
        if (check.blocked()) {
            return new ChatResponse(null, req.model(), 0L, 0, 0, 0.0, null, guardrailInfo);
        }

        Model model = modelService.requireModel(req.model());
        boolean jsonMode = Boolean.TRUE.equals(req.jsonMode()) && model.isSupportsJson();

        try {
            OpenAiClient.ChatResult result = openAiClient.chat(req.model(), renderedSystem,
                    renderedUser, req.temperature(), req.maxTokens(), jsonMode);
            Double cost = UsageService.estimateCost(model, result.promptTokens(), result.completionTokens());
            usageService.record(user, "PLAYGROUND", req.model(), result.promptTokens(),
                    result.completionTokens(), cost, result.latencyMs(), true);

            PromptExecution exec = PromptExecution.builder()
                    .user(user).model(req.model()).output(result.content())
                    .variables(Jsons.toJson(req.variables()))
                    .latencyMs(result.latencyMs()).promptTokens(result.promptTokens())
                    .completionTokens(result.completionTokens())
                    .status(PromptExecution.Status.SUCCESS).build();
            PromptExecution saved = executionRepository.save(exec);

            return new ChatResponse(result.content(), req.model(), result.latencyMs(),
                    result.promptTokens(), result.completionTokens(), cost, saved.getId(), guardrailInfo);
        } catch (Exception e) {
            usageService.record(user, "PLAYGROUND", req.model(), null, null, null, null, false);
            if (e instanceof ApiException ae) throw ae;
            throw ApiException.upstream(e.getMessage());
        }
    }

    @Transactional
    public CompareResponse compare(CompareRequest req) {
        if (req.models() == null || req.models().isEmpty()) {
            throw ApiException.badRequest("At least one model is required");
        }
        if (req.models().size() > 4) {
            throw ApiException.badRequest("Maximum 4 models per comparison");
        }
        List<ChatResponse> results = new ArrayList<>();
        for (String model : req.models()) {
            results.add(chat(new ChatRequest(model, req.systemPrompt(), req.userPrompt(),
                    req.temperature(), req.maxTokens(), false, req.variables(), null)));
        }
        return new CompareResponse(results);
    }

    @Transactional(readOnly = true)
    public Page<PlaygroundHistoryResponse> history(int page, int size) {
        User user = currentUser.get();
        return executionRepository.findByUser(user,
                PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(e -> new PlaygroundHistoryResponse(e.getId(), e.getModel(), e.getOutput(),
                        e.getLatencyMs(), e.getPromptTokens(), e.getCompletionTokens(),
                        modelService.estimateCost(e.getModel(), e.getPromptTokens(), e.getCompletionTokens()),
                        e.getStatus().name(), e.getCreatedAt()));
    }

    @Transactional
    public UUID saveExperiment(SaveExperimentRequest req) {
        User user = currentUser.get();
        Experiment exp = Experiment.builder()
                .owner(user).name(req.name()).description(req.description())
                .type("MODEL_COMPARE").status(Experiment.Status.COMPLETED)
                .config(Jsons.toJson(Map.of("request", req.requestJson(), "response", req.responseJson())))
                .build();
        Experiment saved = experimentRepository.save(exp);
        experimentResultRepository.save(ExperimentResult.builder()
                .experiment(saved).label("playground-result")
                .output(req.responseJson()).metrics(req.requestJson()).build());
        return saved.getId();
    }

    private Map<String, Object> guardrailMeta(GuardrailResult check) {
        if (check.findings().isEmpty()) return null;
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("decision", check.decision().name());
        meta.put("findings", check.findings().stream()
                .map(f -> Map.of("check", f.checkType(), "severity", f.severity(), "decision", f.decision(),
                        "details", f.details()))
                .toList());
        return meta;
    }
}
