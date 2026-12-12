package com.promptforge.service;

import com.promptforge.agent.Agent;
import com.promptforge.dto.AgentDtos.*;
import com.promptforge.entity.AgentExecution;
import com.promptforge.entity.User;
import com.promptforge.exception.ApiException;
import com.promptforge.prompt.Jsons;
import com.promptforge.repository.AgentExecutionRepository;
import com.promptforge.security.CurrentUser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.*;

/**
 * Central orchestrator for specialized agents. Enforces approval checkpoints,
 * execution timeouts, structured outputs and full execution traces.
 */
@Slf4j
@Service
public class AgentOrchestrator {

    private final List<Agent> agents;
    private final AgentExecutionRepository executionRepository;
    private final CurrentUser currentUser;
    private final ExecutorService executor = Executors.newFixedThreadPool(4);

    public AgentOrchestrator(List<Agent> agents, AgentExecutionRepository executionRepository,
                             CurrentUser currentUser) {
        this.agents = agents;
        this.executionRepository = executionRepository;
        this.currentUser = currentUser;
    }

    public List<AgentInfo> listAgents() {
        return agents.stream()
                .map(a -> new AgentInfo(a.type(), a.name(), a.description(), a.requiresApproval()))
                .toList();
    }

    /** Start an agent run. If approval is required and not granted, parks at WAITING_APPROVAL. */
    @Transactional
    public ExecutionResponse run(RunRequest req) {
        User user = currentUser.get();
        Agent agent = findAgent(req.agentType());

        AgentExecution exec = AgentExecution.builder()
                .owner(user).agentType(agent.type()).task(req.task())
                .status(AgentExecution.Status.PENDING)
                .input(Jsons.toJson(req.input()))
                .requiresApproval(agent.requiresApproval())
                .build();
        exec = executionRepository.save(exec);

        if (agent.requiresApproval() && !Boolean.TRUE.equals(req.approve())) {
            exec.setStatus(AgentExecution.Status.WAITING_APPROVAL);
            exec = executionRepository.save(exec);
            return toResponse(exec);
        }
        exec.setApproved(Boolean.TRUE.equals(req.approve()) || !agent.requiresApproval());
        return executeAsync(exec.getId(), agent);
    }

    /** Approve a parked execution and run it. */
    @Transactional
    public ExecutionResponse approve(UUID executionId) {
        AgentExecution exec = loadExecution(executionId);
        if (exec.getStatus() != AgentExecution.Status.WAITING_APPROVAL) {
            throw ApiException.conflict("Execution is not waiting for approval");
        }
        exec.setApproved(true);
        executionRepository.save(exec);
        Agent agent = findAgent(exec.getAgentType());
        return executeAsync(exec.getId(), agent);
    }

    private ExecutionResponse executeAsync(UUID execId, Agent agent) {
        // Mark RUNNING then execute with timeout on a worker thread
        AgentExecution exec = executionRepository.findById(execId)
                .orElseThrow(() -> ApiException.notFound("Execution not found"));
        exec.setStatus(AgentExecution.Status.RUNNING);
        executionRepository.save(exec);

        Agent.AgentContext ctx = new Agent.AgentContext(
                exec.getOwner().getId(), exec.getTask(), Jsons.toMap(exec.getInput()),
                openAiProvider, exec.getOwner());

        long start = System.currentTimeMillis();
        Future<Agent.AgentResult> future = executor.submit(() -> agent.execute(ctx));
        try {
            Agent.AgentResult result = future.get(agent.timeoutMs(), TimeUnit.MILLISECONDS);
            exec.setStatus(AgentExecution.Status.COMPLETED);
            exec.setOutput(Jsons.toJson(result.output()));
            exec.setTrace(Jsons.toJson(result.trace()));
            exec.setDurationMs(System.currentTimeMillis() - start);
        } catch (TimeoutException e) {
            future.cancel(true);
            exec.setStatus(AgentExecution.Status.FAILED);
            exec.setError("Agent execution timed out after " + agent.timeoutMs() + "ms");
            exec.setDurationMs(System.currentTimeMillis() - start);
        } catch (ExecutionException e) {
            exec.setStatus(AgentExecution.Status.FAILED);
            exec.setError(e.getCause() != null ? e.getCause().getMessage() : e.getMessage());
            exec.setDurationMs(System.currentTimeMillis() - start);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            exec.setStatus(AgentExecution.Status.FAILED);
            exec.setError("Interrupted");
        }
        exec = executionRepository.save(exec);
        return toResponse(exec);
    }

    // Provider indirection keeps orchestrator decoupled from agent->service cycles
    private com.promptforge.ai.OpenAiClient openAiProvider;

    @org.springframework.beans.factory.annotation.Autowired
    public void setOpenAiProvider(com.promptforge.ai.OpenAiClient openAi) {
        this.openAiProvider = openAi;
    }

    @Transactional(readOnly = true)
    public Page<ExecutionResponse> listExecutions(int page, int size, String status) {
        User user = currentUser.get();
        PageRequest pageable = PageRequest.of(page, Math.min(size, 100),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<AgentExecution> result;
        if (status != null && !status.isBlank()) {
            result = executionRepository.findByOwnerAndStatus(user,
                    AgentExecution.Status.valueOf(status.toUpperCase()), pageable);
        } else {
            result = executionRepository.findByOwner(user, pageable);
        }
        return result.map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public ExecutionResponse getExecution(UUID id) {
        return toResponse(loadExecution(id));
    }

    private Agent findAgent(String type) {
        return agents.stream()
                .filter(a -> a.type().equalsIgnoreCase(type))
                .findFirst()
                .orElseThrow(() -> ApiException.badRequest("Unknown agent type: " + type
                        + ". Available: " + agents.stream().map(Agent::type).toList()));
    }

    private AgentExecution loadExecution(UUID id) {
        AgentExecution e = executionRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Agent execution not found"));
        User user = currentUser.get();
        if (!e.getOwner().getId().equals(user.getId()) && user.getRole() != User.Role.ADMIN) {
            throw ApiException.forbidden("Access denied");
        }
        return e;
    }

    @SuppressWarnings("unchecked")
    private ExecutionResponse toResponse(AgentExecution e) {
        List<Map<String, Object>> trace = Jsons.toList(e.getTrace()) == null ? List.of()
                : Jsons.toList(e.getTrace()).stream()
                    .filter(Map.class::isInstance).map(m -> (Map<String, Object>) m).toList();
        return new ExecutionResponse(e.getId(), e.getAgentType(), e.getTask(), e.getStatus().name(),
                Jsons.toMap(e.getInput()), Jsons.toMap(e.getOutput()), trace, e.getError(),
                e.getDurationMs(), e.isRequiresApproval(), e.getApproved(), e.getCreatedAt());
    }
}
