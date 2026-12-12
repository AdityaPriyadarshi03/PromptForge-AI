package com.promptforge.controller;

import com.promptforge.dto.ObservabilityDtos.*;
import com.promptforge.service.ObservabilityService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ObservabilityController {

    private final ObservabilityService observabilityService;

    public ObservabilityController(ObservabilityService observabilityService) {
        this.observabilityService = observabilityService;
    }

    @GetMapping("/observability/overview")
    public OverviewResponse overview(@RequestParam(defaultValue = "30") int days) {
        return observabilityService.overview(Math.min(Math.max(days, 1), 365));
    }

    @GetMapping("/observability/charts")
    public DashboardCharts charts(@RequestParam(defaultValue = "30") int days) {
        return observabilityService.charts(Math.min(Math.max(days, 1), 365));
    }

    @GetMapping("/observability/usage")
    public PaginatedResponse<UsageRecordResponse> usage(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return PaginatedResponse.of(observabilityService.usageRecords(page, size));
    }

    @GetMapping("/observability/guardrails")
    public PaginatedResponse<GuardrailEventResponse> guardrails(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return PaginatedResponse.of(observabilityService.guardrailEvents(page, size));
    }
}
