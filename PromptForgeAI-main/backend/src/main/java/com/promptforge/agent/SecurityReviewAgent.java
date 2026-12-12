package com.promptforge.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.promptforge.guardrail.GuardrailResult;
import com.promptforge.guardrail.GuardrailService;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Security Review Agent: combines deterministic guardrail checks with an LLM review
 * of a prompt/system for risky patterns. Requires human approval before running
 * the LLM portion.
 */
@Component
public class SecurityReviewAgent extends AbstractAgent {

    private final GuardrailService guardrailService;

    public SecurityReviewAgent(GuardrailService guardrailService) {
        this.guardrailService = guardrailService;
    }

    @Override public String type() { return "SECURITY_REVIEW"; }
    @Override public String name() { return "Security Review Agent"; }
    @Override public String description() { return "Reviews prompts for injection, data leakage and policy risks."; }
    @Override public boolean requiresApproval() { return true; }

    @Override
    public AgentResult execute(AgentContext ctx) {
        List<Map<String, Object>> trace = new ArrayList<>();
        String promptText = ctx.str("promptText");
        if (promptText == null || promptText.isBlank()) {
            promptText = ctx.str("systemPrompt") != null
                    ? ctx.str("systemPrompt") + "\n" + ctx.str("userPrompt") : ctx.task();
        }
        trace(trace, "deterministic_checks", "Running rule-based guardrail checks");

        // Deterministic layer always runs
        GuardrailResult deterministic = guardrailService.checkInput(ctx.owner(), "AGENT_SECURITY", promptText);
        List<Map<String, Object>> findings = new ArrayList<>();
        for (var f : deterministic.findings()) {
            findings.add(Map.of("source", "rule_engine", "check", f.checkType(),
                    "severity", f.severity(), "decision", f.decision(), "details", f.details()));
        }
        trace(trace, "llm_review", "Requesting LLM security review");

        String system = """
                You are a security reviewer for LLM applications. Review the prompt for risks:
                injection susceptibility, data exfiltration, PII handling, policy violations,
                excessive permissions, and unsafe tool usage. Return ONLY JSON:
                {"risk_score": number(0-1), "findings": [{"category": string, "severity": string,
                "description": string, "recommendation": string}], "verdict": string}.
                """;
        String json = callJson(ctx.openAi(), defaultModel(ctx.openAi(), ctx), system,
                "PROMPT TO REVIEW:\n" + truncate(promptText, 12000), 3000);
        JsonNode node = parseJson(json);
        trace(trace, "parse", "LLM review parsed");

        JsonNode llmFindings = node.path("findings");
        if (llmFindings.isArray()) {
            for (JsonNode f : llmFindings) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("source", "llm_review");
                m.put("check", f.path("category").asText("general"));
                m.put("severity", f.path("severity").asText("MEDIUM"));
                m.put("decision", "WARN");
                m.put("details", f.path("description").asText(""));
                m.put("recommendation", f.path("recommendation").asText(""));
                findings.add(m);
            }
        }

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("risk_score", node.path("risk_score").asDouble(-1));
        output.put("verdict", node.path("verdict").asText(""));
        output.put("findings", findings);
        output.put("deterministic_blocked", deterministic.blocked());
        trace(trace, "complete", "Security review complete");
        return new AgentResult(output, trace);
    }
}
