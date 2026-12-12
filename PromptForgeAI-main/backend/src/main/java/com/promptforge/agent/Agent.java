package com.promptforge.agent;

import java.util.*;

public interface Agent {

    String type();

    String name();

    String description();

    /** Whether human approval is required before execution. */
    default boolean requiresApproval() { return false; }

    /** Maximum execution time in milliseconds. */
    default long timeoutMs() { return 120_000; }

    /**
     * Execute the agent. ctx.input contains agent-specific parameters.
     * Implementations must return a structured result and append trace steps.
     */
    AgentResult execute(AgentContext ctx);

    record AgentResult(Map<String, Object> output, List<Map<String, Object>> trace) {
        public static AgentResult of(Map<String, Object> output) {
            return new AgentResult(output, new ArrayList<>());
        }
    }

    /** Shared context passed to agents. */
    record AgentContext(UUID ownerId, String task, Map<String, Object> input,
                        com.promptforge.ai.OpenAiClient openAi, com.promptforge.entity.User owner) {
        public String str(String key) {
            Object v = input == null ? null : input.get(key);
            return v == null ? null : String.valueOf(v);
        }

        @SuppressWarnings("unchecked")
        public Map<String, Object> map(String key) {
            Object v = input == null ? null : input.get(key);
            return v instanceof Map ? (Map<String, Object>) v : null;
        }
    }
}
