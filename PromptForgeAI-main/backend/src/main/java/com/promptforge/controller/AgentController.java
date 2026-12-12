package com.promptforge.controller;

import com.promptforge.dto.AgentDtos.*;
import com.promptforge.dto.ObservabilityDtos.PaginatedResponse;
import com.promptforge.service.AgentOrchestrator;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/agents")
public class AgentController {

    private final AgentOrchestrator orchestrator;

    public AgentController(AgentOrchestrator orchestrator) {
        this.orchestrator = orchestrator;
    }

    @GetMapping
    public List<AgentInfo> listAgents() {
        return orchestrator.listAgents();
    }

    @PostMapping("/run")
    public ExecutionResponse run(@Valid @RequestBody RunRequest req) {
        return orchestrator.run(req);
    }

    @GetMapping("/executions")
    public PaginatedResponse<ExecutionResponse> listExecutions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status) {
        return PaginatedResponse.of(orchestrator.listExecutions(page, size, status));
    }

    @GetMapping("/executions/{id}")
    public ExecutionResponse getExecution(@PathVariable UUID id) {
        return orchestrator.getExecution(id);
    }

    @PostMapping("/executions/{id}/approve")
    public ExecutionResponse approve(@PathVariable UUID id) {
        return orchestrator.approve(id);
    }
}
