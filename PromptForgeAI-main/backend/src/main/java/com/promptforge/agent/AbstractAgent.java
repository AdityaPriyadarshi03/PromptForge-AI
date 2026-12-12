package com.promptforge.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.promptforge.ai.OpenAiClient;
import com.promptforge.exception.ApiException;
import lombok.extern.slf4j.Slf4j;

import java.util.*;

/** Shared helpers for LLM-backed agents: tracing, structured output parsing, limits. */
@Slf4j
public abstract class AbstractAgent implements Agent {

    protected final ObjectMapper objectMapper = new ObjectMapper();

    protected void trace(List<Map<String, Object>> trace, String step, String detail) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("step", step);
        entry.put("detail", detail);
        entry.put("at", java.time.Instant.now().toString());
        trace.add(entry);
    }

    protected String callJson(OpenAiClient openAi, String model, String system, String user,
                              int maxTokens) {
        OpenAiClient.ChatResult result = openAi.chat(model, system, user, 0.3, maxTokens, true);
        return stripCodeFence(result.content());
    }

    protected JsonNode parseJson(String content) {
        try {
            return objectMapper.readTree(content);
        } catch (Exception e) {
            throw ApiException.unprocessable("Agent produced unparseable structured output");
        }
    }

    protected String stripCodeFence(String content) {
        if (content == null) return "";
        String t = content.trim();
        if (t.startsWith("```")) {
            int nl = t.indexOf('\n');
            int fence = t.lastIndexOf("```");
            if (nl > 0 && fence > nl) return t.substring(nl + 1, fence).trim();
        }
        return t;
    }

    protected String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…[truncated]";
    }

    protected String defaultModel(OpenAiClient openAi, Agent.AgentContext ctx) {
        String m = ctx.str("model");
        return m != null && !m.isBlank() ? m : openAi.defaultModel();
    }
}
