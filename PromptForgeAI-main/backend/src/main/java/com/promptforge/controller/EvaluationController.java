package com.promptforge.controller;

import com.promptforge.dto.EvaluationDtos.*;
import com.promptforge.service.EvaluationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class EvaluationController {

    private final EvaluationService evaluationService;

    public EvaluationController(EvaluationService evaluationService) {
        this.evaluationService = evaluationService;
    }

    // ---------- Datasets ----------

    @PostMapping("/datasets")
    @ResponseStatus(HttpStatus.CREATED)
    public DatasetResponse createDataset(@Valid @RequestBody DatasetRequest req) {
        return evaluationService.createDataset(req);
    }

    @GetMapping("/datasets")
    public List<DatasetResponse> listDatasets() {
        return evaluationService.listDatasets();
    }

    @DeleteMapping("/datasets/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDataset(@PathVariable UUID id) {
        evaluationService.deleteDataset(id);
    }

    @PostMapping("/datasets/{id}/cases")
    @ResponseStatus(HttpStatus.CREATED)
    public CaseResponse addCase(@PathVariable UUID id, @Valid @RequestBody CaseRequest req) {
        return evaluationService.addCase(id, req);
    }

    @PostMapping("/datasets/{id}/cases/bulk")
    @ResponseStatus(HttpStatus.CREATED)
    public List<CaseResponse> addCasesBulk(@PathVariable UUID id,
                                           @Valid @RequestBody List<CaseRequest> cases) {
        return evaluationService.addCasesBulk(id, cases);
    }

    @GetMapping("/datasets/{id}/cases")
    public List<CaseResponse> listCases(@PathVariable UUID id) {
        return evaluationService.listCases(id);
    }

    @DeleteMapping("/datasets/{id}/cases/{caseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCase(@PathVariable UUID id, @PathVariable UUID caseId) {
        evaluationService.deleteCase(id, caseId);
    }

    // ---------- Runs ----------

    @PostMapping("/evaluations/run")
    @ResponseStatus(HttpStatus.CREATED)
    public RunResponse runEvaluation(@Valid @RequestBody RunRequest req) {
        return evaluationService.runEvaluation(req);
    }

    @GetMapping("/evaluations/runs")
    public List<RunResponse> listRuns() {
        return evaluationService.listRuns();
    }

    @GetMapping("/evaluations/runs/{id}")
    public RunDetail getRun(@PathVariable UUID id) {
        return evaluationService.getRun(id);
    }
}
