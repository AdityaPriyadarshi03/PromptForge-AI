package com.promptforge.controller;

import com.promptforge.dto.PromptDtos.*;
import com.promptforge.dto.ObservabilityDtos.PaginatedResponse;
import com.promptforge.service.PromptService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/prompts")
public class PromptController {

    private final PromptService promptService;

    public PromptController(PromptService promptService) {
        this.promptService = promptService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PromptResponse create(@Valid @RequestBody PromptRequest req) {
        return promptService.createPrompt(req);
    }

    @GetMapping
    public PaginatedResponse<PromptResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String search) {
        Page<PromptResponse> p = promptService.listPrompts(page, size, category, search);
        return PaginatedResponse.of(p);
    }

    @GetMapping("/{id}")
    public PromptResponse get(@PathVariable UUID id) {
        return promptService.getPrompt(id);
    }

    @PutMapping("/{id}")
    public PromptResponse update(@PathVariable UUID id, @Valid @RequestBody PromptRequest req) {
        return promptService.updatePrompt(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        promptService.deletePrompt(id);
    }

    // ---------- Versions ----------

    @PostMapping("/{id}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    public PromptVersionResponse createVersion(@PathVariable UUID id,
                                               @Valid @RequestBody PromptVersionRequest req) {
        return promptService.createVersion(id, req);
    }

    @GetMapping("/{id}/versions")
    public List<PromptVersionResponse> listVersions(@PathVariable UUID id) {
        return promptService.listVersions(id);
    }

    @GetMapping("/{id}/versions/{versionNo}")
    public PromptVersionResponse getVersion(@PathVariable UUID id, @PathVariable int versionNo) {
        return promptService.getVersion(id, versionNo);
    }

    @PostMapping("/{id}/versions/{versionNo}/restore")
    public PromptVersionResponse restoreVersion(@PathVariable UUID id, @PathVariable int versionNo) {
        return promptService.restoreVersion(id, versionNo);
    }

    @GetMapping("/{id}/executions")
    public PaginatedResponse<ExecutionResponse> executions(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return PaginatedResponse.of(promptService.listExecutions(id, page, size));
    }

    // ---------- Preview & Execute ----------

    @PostMapping("/preview")
    public PreviewResponse preview(@RequestParam(required = false) UUID promptId,
                                   @RequestParam(required = false) Integer versionNo,
                                   @Valid @RequestBody PreviewRequest req) {
        return promptService.preview(promptId, versionNo, req);
    }

    @PostMapping("/execute")
    public ExecutionResponse execute(@Valid @RequestBody ExecuteRequest req) {
        return promptService.execute(req);
    }
}
