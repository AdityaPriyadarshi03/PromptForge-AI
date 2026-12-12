package com.promptforge.service;

import com.promptforge.ai.OpenAiClient;
import com.promptforge.dto.PromptDtos.*;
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
public class PromptService {

    private final PromptRepository promptRepository;
    private final PromptVersionRepository versionRepository;
    private final PromptExecutionRepository executionRepository;
    private final ModelService modelService;
    private final OpenAiClient openAiClient;
    private final GuardrailService guardrailService;
    private final UsageService usageService;
    private final CurrentUser currentUser;

    public PromptService(PromptRepository promptRepository, PromptVersionRepository versionRepository,
                         PromptExecutionRepository executionRepository, ModelService modelService,
                         OpenAiClient openAiClient, GuardrailService guardrailService,
                         UsageService usageService, CurrentUser currentUser) {
        this.promptRepository = promptRepository;
        this.versionRepository = versionRepository;
        this.executionRepository = executionRepository;
        this.modelService = modelService;
        this.openAiClient = openAiClient;
        this.guardrailService = guardrailService;
        this.usageService = usageService;
        this.currentUser = currentUser;
    }

    // ---------- Prompt CRUD ----------

    @Transactional
    public PromptResponse createPrompt(PromptRequest req) {
        User owner = currentUser.get();
        Prompt p = Prompt.builder()
                .owner(owner).name(req.name().trim()).description(req.description())
                .category(req.category()).tags(req.tags()).build();
        return toResponse(promptRepository.save(p));
    }

    @Transactional(readOnly = true)
    public Page<PromptResponse> listPrompts(int page, int size, String category, String search) {
        User owner = currentUser.get();
        PageRequest pageable = PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "updatedAt"));
        Page<Prompt> result;
        if (search != null && !search.isBlank()) {
            result = promptRepository.findByNameContainingIgnoreCaseAndOwner(search, owner, pageable);
        } else if (category != null && !category.isBlank()) {
            result = promptRepository.findByOwnerAndCategory(owner, category, pageable);
        } else {
            result = promptRepository.findByOwner(owner, pageable);
        }
        return result.map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public PromptResponse getPrompt(UUID id) {
        return toResponse(loadOwnedPrompt(id));
    }

    @Transactional
    public PromptResponse updatePrompt(UUID id, PromptRequest req) {
        Prompt p = loadOwnedPrompt(id);
        p.setName(req.name().trim());
        p.setDescription(req.description());
        p.setCategory(req.category());
        p.setTags(req.tags());
        return toResponse(promptRepository.save(p));
    }

    @Transactional
    public void deletePrompt(UUID id) {
        promptRepository.delete(loadOwnedPrompt(id));
    }

    // ---------- Versioning ----------

    @Transactional
    public PromptVersionResponse createVersion(UUID promptId, PromptVersionRequest req) {
        Prompt prompt = loadOwnedPrompt(promptId);
        PromptVersion v = PromptVersion.builder()
                .prompt(prompt)
                .versionNo(nextVersionNo(prompt))
                .systemPrompt(req.systemPrompt())
                .userPrompt(req.userPrompt())
                .variables(Jsons.toJson(req.variables() == null ? List.of() : req.variables()))
                .model(req.model())
                .temperature(req.temperature())
                .maxTokens(req.maxTokens())
                .notes(req.notes())
                .createdBy(currentUser.get())
                .build();
        return toVersionResponse(versionRepository.save(v));
    }

    @Transactional(readOnly = true)
    public List<PromptVersionResponse> listVersions(UUID promptId) {
        Prompt prompt = loadOwnedPrompt(promptId);
        return versionRepository.findByPromptOrderByVersionNoDesc(prompt).stream()
                .map(this::toVersionResponse).toList();
    }

    @Transactional(readOnly = true)
    public PromptVersionResponse getVersion(UUID promptId, int versionNo) {
        Prompt prompt = loadOwnedPrompt(promptId);
        return versionRepository.findByPromptAndVersionNo(prompt, versionNo)
                .map(this::toVersionResponse)
                .orElseThrow(() -> ApiException.notFound("Version not found"));
    }

    /** Restore an old version by creating a new version with identical content. */
    @Transactional
    public PromptVersionResponse restoreVersion(UUID promptId, int versionNo) {
        Prompt prompt = loadOwnedPrompt(promptId);
        PromptVersion source = versionRepository.findByPromptAndVersionNo(prompt, versionNo)
                .orElseThrow(() -> ApiException.notFound("Version not found"));
        PromptVersion copy = PromptVersion.builder()
                .prompt(prompt)
                .versionNo(nextVersionNo(prompt))
                .systemPrompt(source.getSystemPrompt())
                .userPrompt(source.getUserPrompt())
                .variables(source.getVariables())
                .model(source.getModel())
                .temperature(source.getTemperature())
                .maxTokens(source.getMaxTokens())
                .notes("Restored from v" + versionNo)
                .createdBy(currentUser.get())
                .build();
        return toVersionResponse(versionRepository.save(copy));
    }

    @Transactional(readOnly = true)
    public Page<ExecutionResponse> listExecutions(UUID promptId, int page, int size) {
        Prompt prompt = loadOwnedPrompt(promptId);
        return executionRepository.findAll(
                (root, q, cb) -> cb.equal(root.get("prompt"), prompt),
                PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(this::toExecutionResponse);
    }

    // ---------- Preview & Execute ----------

    @Transactional(readOnly = true)
    public PreviewResponse preview(UUID promptId, Integer versionNo, PreviewRequest req) {
        String system;
        String user;
        Set<String> vars;
        if (promptId != null) {
            Prompt prompt = loadOwnedPrompt(promptId);
            PromptVersion v = versionNo != null
                    ? versionRepository.findByPromptAndVersionNo(prompt, versionNo)
                        .orElseThrow(() -> ApiException.notFound("Version not found"))
                    : versionRepository.findByPromptOrderByVersionNoDesc(prompt).stream().findFirst()
                        .orElseThrow(() -> ApiException.notFound("No versions exist for this prompt"));
            system = v.getSystemPrompt();
            user = v.getUserPrompt();
            vars = new LinkedHashSet<>(Jsons.fromJson(v.getVariables(), List.class) == null
                    ? List.of() : Jsons.fromJson(v.getVariables(), List.class).stream().map(String::valueOf).toList());
            Set<String> templateVars = PromptRenderer.extractVariables((system == null ? "" : system) + "\n" + user);
            vars.addAll(templateVars);
        } else {
            system = req.systemPrompt();
            user = req.userPrompt();
            vars = PromptRenderer.extractVariables((system == null ? "" : system) + "\n" + user);
        }
        Map<String, String> provided = req.variables() == null ? Map.of() : req.variables();
        List<String> missing = PromptRenderer.missingVariables(user + "\n" + (system == null ? "" : system), provided);
        return new PreviewResponse(system, user, vars,
                safeRender(system, provided), safeRender(user, provided), missing);
    }

    private String safeRender(String template, Map<String, String> vars) {
        try {
            return PromptRenderer.render(template, vars);
        } catch (ApiException e) {
            return template;
        }
    }

    @Transactional
    public ExecutionResponse execute(ExecuteRequest req) {
        User user = currentUser.get();
        String system = req.systemPrompt();
        String userPrompt = req.userPrompt();
        String modelName = req.model() != null ? req.model() : openAiClient.defaultModel();
        Prompt prompt = null;
        PromptVersion version = null;
        Double temperature = req.temperature();
        Integer maxTokens = req.maxTokens();

        if (req.promptId() != null) {
            final Prompt loadedPrompt = loadOwnedPrompt(req.promptId());
            prompt = loadedPrompt;
            if (req.versionId() != null) {
                version = versionRepository.findById(req.versionId())
                        .filter(v -> v.getPrompt().getId().equals(loadedPrompt.getId()))
                        .orElseThrow(() -> ApiException.notFound("Version not found"));
            } else {
                version = versionRepository.findByPromptOrderByVersionNoDesc(prompt).stream().findFirst()
                        .orElseThrow(() -> ApiException.notFound("No versions exist for this prompt"));
            }
            system = version.getSystemPrompt();
            userPrompt = version.getUserPrompt();
            if (req.model() == null && version.getModel() != null) modelName = version.getModel();
            if (temperature == null) temperature = version.getTemperature();
            if (maxTokens == null) maxTokens = version.getMaxTokens();
        }
        if (userPrompt == null || userPrompt.isBlank()) {
            throw ApiException.badRequest("userPrompt is required");
        }

        Model model = modelService.requireModel(modelName);
        Map<String, String> vars = req.variables() == null ? Map.of() : req.variables();
        String renderedSystem = PromptRenderer.render(system, vars);
        String renderedUser = PromptRenderer.render(userPrompt, vars);

        // Guardrail input check
        GuardrailResult inputCheck = guardrailService.checkInput(user, "PROMPT", renderedUser);
        PromptExecution exec = PromptExecution.builder()
                .prompt(prompt).version(version).user(user).model(modelName)
                .variables(Jsons.toJson(vars))
                .status(PromptExecution.Status.SUCCESS)
                .build();
        if (inputCheck.blocked()) {
            exec.setStatus(PromptExecution.Status.BLOCKED);
            exec.setError(inputCheck.findings().stream()
                    .map(f -> f.checkType() + ": " + f.details())
                    .reduce((a, b) -> a + "; " + b).orElse("Blocked by guardrails"));
            executionRepository.save(exec);
            return toExecutionResponse(exec);
        }

        try {
            OpenAiClient.ChatResult result = openAiClient.chat(modelName, renderedSystem, renderedUser,
                    temperature, maxTokens, false);
            exec.setOutput(result.content());
            exec.setLatencyMs(result.latencyMs());
            exec.setPromptTokens(result.promptTokens());
            exec.setCompletionTokens(result.completionTokens());
            Double cost = UsageService.estimateCost(model, result.promptTokens(), result.completionTokens());
            usageService.record(user, "PROMPT", modelName, result.promptTokens(), result.completionTokens(),
                    cost, result.latencyMs(), true);
            executionRepository.save(exec);
            return toExecutionResponse(exec);
        } catch (Exception e) {
            exec.setStatus(PromptExecution.Status.FAILED);
            exec.setError(e.getMessage());
            usageService.record(user, "PROMPT", modelName, null, null, null, null, false);
            executionRepository.save(exec);
            throw e instanceof ApiException ae ? ae : ApiException.upstream(e.getMessage());
        }
    }

    // ---------- Mapping ----------

    private Prompt loadOwnedPrompt(UUID id) {
        Prompt p = promptRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Prompt not found"));
        User user = currentUser.get();
        if (!p.getOwner().getId().equals(user.getId()) && user.getRole() != User.Role.ADMIN) {
            throw ApiException.forbidden("You do not own this prompt");
        }
        return p;
    }

    private int nextVersionNo(Prompt prompt) {
        return versionRepository.countByPrompt(prompt) + 1;
    }

    private PromptResponse toResponse(Prompt p) {
        List<PromptVersion> versions = versionRepository.findByPromptOrderByVersionNoDesc(p);
        PromptVersionResponse latest = versions.isEmpty() ? null : toVersionResponse(versions.get(0));
        return new PromptResponse(p.getId(), p.getName(), p.getDescription(), p.getCategory(), p.getTags(),
                versions.size(), latest, p.getCreatedAt(), p.getUpdatedAt());
    }

    private PromptVersionResponse toVersionResponse(PromptVersion v) {
        List<String> vars = Jsons.fromJson(v.getVariables(), List.class) == null ? List.of()
                : Jsons.fromJson(v.getVariables(), List.class).stream().map(String::valueOf).toList();
        return new PromptVersionResponse(v.getId(), v.getPrompt().getId(), v.getVersionNo(),
                v.getSystemPrompt(), v.getUserPrompt(), vars, v.getModel(), v.getTemperature(),
                v.getMaxTokens(), v.getNotes(), v.getCreatedAt());
    }

    private ExecutionResponse toExecutionResponse(PromptExecution e) {
        return new ExecutionResponse(e.getId(),
                e.getPrompt() != null ? e.getPrompt().getId() : null,
                e.getVersion() != null ? e.getVersion().getId() : null,
                e.getModel(), e.getOutput(), e.getLatencyMs(), e.getPromptTokens(),
                e.getCompletionTokens(), e.getStatus().name(), e.getError(), e.getCreatedAt());
    }
}
