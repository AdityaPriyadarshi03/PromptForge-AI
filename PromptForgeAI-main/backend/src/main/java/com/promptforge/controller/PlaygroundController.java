package com.promptforge.controller;

import com.promptforge.dto.PlaygroundDtos.*;
import com.promptforge.dto.ObservabilityDtos.PaginatedResponse;
import com.promptforge.service.ModelService;
import com.promptforge.service.PlaygroundService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api")
public class PlaygroundController {

    private final PlaygroundService playgroundService;
    private final ModelService modelService;

    public PlaygroundController(PlaygroundService playgroundService, ModelService modelService) {
        this.playgroundService = playgroundService;
        this.modelService = modelService;
    }

    @GetMapping("/models")
    public ModelCatalogResponse models() {
        return modelService.catalog();
    }

    @PostMapping("/playground/chat")
    public ChatResponse chat(@Valid @RequestBody ChatRequest req) {
        return playgroundService.chat(req);
    }

    @PostMapping("/playground/compare")
    public CompareResponse compare(@Valid @RequestBody CompareRequest req) {
        return playgroundService.compare(req);
    }

    @GetMapping("/playground/history")
    public PaginatedResponse<PlaygroundHistoryResponse> history(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return PaginatedResponse.of(playgroundService.history(page, size));
    }

    @PostMapping("/playground/save-experiment")
    @ResponseStatus(HttpStatus.CREATED)
    public SaveExperimentResponse saveExperiment(@Valid @RequestBody SaveExperimentRequest req) {
        return new SaveExperimentResponse(playgroundService.saveExperiment(req));
    }

    public record SaveExperimentResponse(UUID id) {}
}
