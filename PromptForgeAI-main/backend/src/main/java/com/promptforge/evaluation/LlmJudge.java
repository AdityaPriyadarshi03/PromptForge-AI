package com.promptforge.evaluation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promptforge.ai.OpenAiClient;
import com.promptforge.exception.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * LLM-as-a-judge: asks a model to score an answer against explicit criteria and
 * returns structured JSON scores with explanations. Results are heuristic
 * judgments, not ground truth.
 */
@Slf4j
@Service
public class LlmJudge {

    private final OpenAiClient openAiClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public LlmJudge(OpenAiClient openAiClient) {
        this.openAiClient = openAiClient;
    }

    public record JudgeScore(String metric, double score, String explanation) {}

    /**
     * Score an answer. criteria maps metric name -> description.
     */
    public List<JudgeScore> judge(String model, String input, String context,
                                 String expectedOutput, String answer,
                                 Map<String, String> criteria) {
        if (!openAiClient.isConfigured()) {
            throw ApiException.unprocessable("OPENAI_API_KEY is not configured; LLM-as-a-judge unavailable");
        }
        StringBuilder sb = new StringBuilder();
        sb.append("You are an expert AI evaluation judge. Score the ANSWER on each metric from 0.0 to 1.0.\n");
        sb.append("Return ONLY a JSON object: {\"scores\": [{\"metric\": ..., \"score\": ..., \"explanation\": ...}]}.\n\n");
        sb.append("QUESTION/INPUT:\n").append(truncate(input, 4000)).append("\n\n");
        if (context != null && !context.isBlank()) {
            sb.append("CONTEXT:\n").append(truncate(context, 4000)).append("\n\n");
        }
        if (expectedOutput != null && !expectedOutput.isBlank()) {
            sb.append("EXPECTED OUTPUT:\n").append(truncate(expectedOutput, 4000)).append("\n\n");
        }
        sb.append("ANSWER:\n").append(truncate(answer, 6000)).append("\n\nMETRICS:\n");
        criteria.forEach((k, v) -> sb.append("- ").append(k).append(": ").append(v).append("\n"));

        OpenAiClient.ChatResult result = openAiClient.chat(model,
                "You output only valid JSON.", sb.toString(), 0.0, 2000, true);

        try {
            JsonNode root = objectMapper.readTree(stripCodeFence(result.content()));
            JsonNode scores = root.path("scores");
            List<JudgeScore> out = new ArrayList<>();
            if (scores.isArray()) {
                for (JsonNode s : scores) {
                    out.add(new JudgeScore(
                            s.path("metric").asText("unknown"),
                            Math.max(0, Math.min(1, s.path("score").asDouble(0))),
                            s.path("explanation").asText("")));
                }
            }
            return out;
        } catch (Exception e) {
            log.warn("Failed to parse judge response: {}", result.content());
            throw ApiException.upstream("LLM judge returned unparseable output");
        }
    }

    private String stripCodeFence(String content) {
        String t = content.trim();
        if (t.startsWith("```")) {
            int firstNewline = t.indexOf('\n');
            int lastFence = t.lastIndexOf("```");
            if (firstNewline > 0 && lastFence > firstNewline) {
                return t.substring(firstNewline + 1, lastFence).trim();
            }
        }
        return t;
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…[truncated]";
    }
}
