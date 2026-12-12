package com.promptforge.service;

import com.promptforge.ai.OpenAiClient;
import com.promptforge.dto.ExperimentDtos.*;
import com.promptforge.entity.*;
import com.promptforge.exception.ApiException;
import com.promptforge.observability.UsageService;
import com.promptforge.prompt.Jsons;
import com.promptforge.prompt.PromptRenderer;
import com.promptforge.repository.*;
import com.promptforge.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class ExperimentService {

    private final ExperimentRepository experimentRepository;
    private final ExperimentResultRepository resultRepository;
    private final PromptVersionRepository versionRepository;
    private final ModelService modelService;
    private final OpenAiClient openAiClient;
    private final UsageService usageService;
    private final CurrentUser currentUser;

    public ExperimentService(ExperimentRepository experimentRepository,
                             ExperimentResultRepository resultRepository,
                             PromptVersionRepository versionRepository,
                             ModelService modelService, OpenAiClient openAiClient,
                             UsageService usageService, CurrentUser currentUser) {
        this.experimentRepository = experimentRepository;
        this.resultRepository = resultRepository;
        this.versionRepository = versionRepository;
        this.modelService = modelService;
        this.openAiClient = openAiClient;
        this.usageService = usageService;
        this.currentUser = currentUser;
    }

    @Transactional
    public ExperimentResponse create(ExperimentRequest req) {
        if (!Set.of("MODEL_COMPARE", "PROMPT_COMPARE", "EVAL_RUN").contains(req.type())) {
            throw ApiException.badRequest("type must be MODEL_COMPARE, PROMPT_COMPARE or EVAL_RUN");
        }
        Experiment e = Experiment.builder()
                .owner(currentUser.get()).name(req.name()).description(req.description())
                .type(req.type()).config(Jsons.toJson(req.config())).build();
        return toResponse(experimentRepository.save(e));
    }

    @Transactional(readOnly = true)
    public List<ExperimentResponse> list() {
        User owner = currentUser.get();
        return experimentRepository.findByOwner(owner,
                org.springframework.data.domain.PageRequest.of(0, 100,
                        org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createdAt")))
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ExperimentResponse get(UUID id) {
        return toResponse(loadExperiment(id));
    }

    @Transactional
    public void delete(UUID id) {
        experimentRepository.delete(loadExperiment(id));
    }

    /**
     * Run a comparison experiment: each variant produces one ExperimentResult.
     * Variants may reference a stored prompt version or inline prompts.
     */
    @Transactional
    public ExperimentResponse runCompare(UUID experimentId, RunCompareRequest req) {
        Experiment exp = loadExperiment(experimentId);
        if (req.variants() == null || req.variants().isEmpty()) {
            throw ApiException.badRequest("At least one variant is required");
        }
        if (req.variants().size() > 6) {
            throw ApiException.badRequest("Maximum 6 variants per experiment");
        }
        exp.setStatus(Experiment.Status.RUNNING);
        experimentRepository.save(exp);

        User user = currentUser.get();
        try {
            for (CompareVariant variant : req.variants()) {
                String system = variant.systemPrompt();
                String userPrompt = variant.userPrompt();
                String model = variant.model();
                Double temperature = variant.temperature();
                Integer maxTokens = variant.maxTokens();

                if (variant.promptVersionId() != null) {
                    PromptVersion v = versionRepository.findById(variant.promptVersionId())
                            .orElseThrow(() -> ApiException.notFound("Prompt version not found"));
                    system = v.getSystemPrompt();
                    userPrompt = v.getUserPrompt();
                    if (model == null) model = v.getModel();
                    if (temperature == null) temperature = v.getTemperature();
                    if (maxTokens == null) maxTokens = v.getMaxTokens();
                }
                if (userPrompt == null || userPrompt.isBlank()) {
                    throw ApiException.badRequest("Variant '" + variant.label() + "' has no userPrompt");
                }
                model = model != null ? model : openAiClient.defaultModel();
                Model catalogModel = modelService.requireModel(model);

                Map<String, String> vars = variant.variables() != null ? variant.variables() : Map.of();
                vars = new HashMap<>(vars);
                vars.putIfAbsent("input", req.input() != null ? req.input() : "");
                String renderedSystem = PromptRenderer.render(system, vars);
                String renderedUser = PromptRenderer.render(userPrompt, vars);

                OpenAiClient.ChatResult result = openAiClient.chat(model, renderedSystem, renderedUser,
                        temperature, maxTokens, false);
                Double cost = UsageService.estimateCost(catalogModel, result.promptTokens(),
                        result.completionTokens());
                usageService.record(user, "EXPERIMENT", model, result.promptTokens(),
                        result.completionTokens(), cost, result.latencyMs(), true);

                resultRepository.save(ExperimentResult.builder()
                        .experiment(exp)
                        .label(variant.label() != null ? variant.label() : model)
                        .model(model)
                        .promptVersion(variant.promptVersionId() != null
                                ? versionRepository.findById(variant.promptVersionId()).orElse(null) : null)
                        .output(result.content())
                        .metrics(Jsons.toJson(Map.of("finishReason",
                                result.finishReason() != null ? result.finishReason() : "")))
                        .latencyMs(result.latencyMs())
                        .promptTokens(result.promptTokens())
                        .completionTokens(result.completionTokens())
                        .costUsd(cost)
                        .build());
            }
            exp.setStatus(Experiment.Status.COMPLETED);
        } catch (Exception e) {
            exp.setStatus(Experiment.Status.FAILED);
            experimentRepository.save(exp);
            if (e instanceof ApiException ae) throw ae;
            throw ApiException.upstream("Experiment failed: " + e.getMessage());
        }
        return toResponse(experimentRepository.save(exp));
    }

    private Experiment loadExperiment(UUID id) {
        Experiment e = experimentRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Experiment not found"));
        User user = currentUser.get();
        if (!e.getOwner().getId().equals(user.getId()) && user.getRole() != User.Role.ADMIN) {
            throw ApiException.forbidden("Access denied");
        }
        return e;
    }

    private ExperimentResponse toResponse(Experiment e) {
        List<ResultResponse> results = resultRepository.findByExperimentOrderByCreatedAt(e).stream()
                .map(r -> new ResultResponse(r.getId(), r.getLabel(), r.getModel(), r.getOutput(),
                        r.getLatencyMs(), r.getPromptTokens(), r.getCompletionTokens(), r.getCostUsd(),
                        Jsons.toMap(r.getMetrics()), r.getCreatedAt()))
                .toList();
        return new ExperimentResponse(e.getId(), e.getName(), e.getDescription(), e.getType(),
                e.getStatus().name(), Jsons.toMap(e.getConfig()), results, e.getCreatedAt(), e.getUpdatedAt());
    }
}
