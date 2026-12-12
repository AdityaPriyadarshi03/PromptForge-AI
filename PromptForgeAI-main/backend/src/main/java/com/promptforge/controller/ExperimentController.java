package com.promptforge.controller;

import com.promptforge.dto.ExperimentDtos.*;
import com.promptforge.service.ExperimentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/experiments")
public class ExperimentController {

    private final ExperimentService experimentService;

    public ExperimentController(ExperimentService experimentService) {
        this.experimentService = experimentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ExperimentResponse create(@Valid @RequestBody ExperimentRequest req) {
        return experimentService.create(req);
    }

    @GetMapping
    public List<ExperimentResponse> list() {
        return experimentService.list();
    }

    @GetMapping("/{id}")
    public ExperimentResponse get(@PathVariable UUID id) {
        return experimentService.get(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        experimentService.delete(id);
    }

    @PostMapping("/{id}/run")
    public ExperimentResponse run(@PathVariable UUID id,
                                  @Valid @RequestBody RunCompareRequest req) {
        return experimentService.runCompare(id, req);
    }
}
