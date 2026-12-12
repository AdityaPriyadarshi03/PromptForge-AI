package com.promptforge.agent;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Evaluation Agent: scores a provided answer against criteria using the LLM judge
 * plus deterministic checks. Does not run full dataset evaluations (use the
 * Evaluation Engine for that).
 */
@Component
public class EvaluationAgent extends AbstractAgent {

    @Override public String type() { return "EVALUATION"; }
    @Override public String name() { return "Evaluation Agent"; }
    @Override public String description() { return "Scores answers against custom criteria with explanations."; }

    @Override
    public AgentResult execute(AgentContext ctx) {
        List<Map<String, Object>> trace = new ArrayList<>();
        String question = ctx.str("question");
        String answer = ctx.str("answer");
        String context = ctx.str("context");
        String expected = ctx.str("expectedOutput");
        if (question == null) question = ctx.task();
        if (answer == null || answer.isBlank()) {
            throw new com.promptforge.exception.ApiException(400, "BAD_REQUEST", "input.answer is required");
        }
        trace(trace, "validate", "Validating evaluation inputs");

        Map<String, Object> criteriaMap = ctx.map("criteria");
        String criteriaText = "Relevance, faithfulness, completeness, clarity";
        if (criteriaMap != null && !criteriaMap.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            criteriaMap.forEach((k, v) -> sb.append("- ").append(k).append(": ").append(v).append("\n"));
            criteriaText = sb.toString();
        }

        String system = """
                You are an expert AI evaluator. Score the ANSWER from 0.0 to 1.0 on each criterion.
                Return ONLY JSON: {"scores": [{"criterion": string, "score": number, "explanation": string}],
                "overall": number, "summary": string}.
                """;
        String user = "QUESTION:\n" + truncate(question, 4000) + "\n\n" +
                (context != null ? "CONTEXT:\n" + truncate(context, 4000) + "\n\n" : "") +
                (expected != null ? "EXPECTED:\n" + truncate(expected, 4000) + "\n\n" : "") +
                "ANSWER:\n" + truncate(answer, 6000) + "\n\nCRITERIA:\n" + criteriaText;

        trace(trace, "llm_call", "Scoring answer with " + defaultModel(ctx.openAi(), ctx));
        String json = callJson(ctx.openAi(), defaultModel(ctx.openAi(), ctx), system, user, 2500);
        JsonNode node = parseJson(json);
        trace(trace, "parse", "Evaluation scores parsed");

        Map<String, Object> output = new LinkedHashMap<>();
        List<Map<String, Object>> scores = new ArrayList<>();
        JsonNode arr = node.path("scores");
        if (arr.isArray()) {
            for (JsonNode s : arr) {
                scores.add(Map.of(
                        "criterion", s.path("criterion").asText(),
                        "score", Math.max(0, Math.min(1, s.path("score").asDouble(0))),
                        "explanation", s.path("explanation").asText("")));
            }
        }
        output.put("scores", scores);
        output.put("overall", node.path("overall").asDouble(-1));
        output.put("summary", node.path("summary").asText(""));
        trace(trace, "complete", "Evaluation complete");
        return new AgentResult(output, trace);
    }
}
