package com.promptforge.agent;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Prompt Optimization Agent: analyzes a prompt and returns an improved
 * system/user prompt pair with explanations. Deterministic tracing.
 */
@Component
public class PromptOptimizationAgent extends AbstractAgent {

    @Override public String type() { return "PROMPT_OPTIMIZER"; }
    @Override public String name() { return "Prompt Optimization Agent"; }
    @Override public String description() { return "Analyzes and rewrites prompts for clarity, structure and output quality."; }

    @Override
    public AgentResult execute(AgentContext ctx) {
        List<Map<String, Object>> trace = new ArrayList<>();
        String systemPrompt = ctx.str("systemPrompt");
        String userPrompt = ctx.str("userPrompt");
        String goal = ctx.str("goal");
        if (userPrompt == null || userPrompt.isBlank()) {
            userPrompt = ctx.task();
        }
        if (userPrompt == null || userPrompt.isBlank()) {
            throw new com.promptforge.exception.ApiException(400, "BAD_REQUEST", "task or input.userPrompt is required");
        }
        trace( trace, "analyze", "Analyzing prompt structure and intent");

        String system = """
                You are an expert prompt engineer. Improve the given prompt for a production LLM application.
                Return ONLY JSON: {"optimizedSystemPrompt": string|null, "optimizedUserPrompt": string,
                "techniques": [string], "explanation": string, "risks": [string]}.
                Keep {{variable}} placeholders intact. Do not invent facts.
                """;
        String user = "GOAL: " + (goal == null ? "general quality" : goal) + "\n\n" +
                "SYSTEM PROMPT:\n" + truncate(systemPrompt, 8000) + "\n\nUSER PROMPT:\n" + truncate(userPrompt, 8000);

        trace(trace, "llm_call", "Requesting optimized prompt from " + defaultModel(ctx.openAi(), ctx));
        String json = callJson(ctx.openAi(), defaultModel(ctx.openAi(), ctx), system, user, 3000);
        JsonNode node = parseJson(json);
        trace(trace, "parse", "Structured optimization result received");

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("optimizedSystemPrompt", node.path("optimizedSystemPrompt").isNull()
                ? null : node.path("optimizedSystemPrompt").asText());
        output.put("optimizedUserPrompt", node.path("optimizedUserPrompt").asText(userPrompt));
        output.put("techniques", toStringList(node.path("techniques")));
        output.put("explanation", node.path("explanation").asText(""));
        output.put("risks", toStringList(node.path("risks")));
        trace(trace, "complete", "Optimization complete");
        return new AgentResult(output, trace);
    }

    private List<String> toStringList(JsonNode node) {
        List<String> out = new ArrayList<>();
        if (node.isArray()) node.forEach(n -> out.add(n.asText()));
        return out;
    }
}
