package com.promptforge.guardrail;

import java.util.List;

/** Aggregate result of running guardrail checks. */
public record GuardrailResult(Decision decision, List<GuardrailFinding> findings, String sanitizedText) {

    public enum Decision { ALLOW, WARN, BLOCK }

    public static GuardrailResult allow(String text) {
        return new GuardrailResult(Decision.ALLOW, List.of(), text);
    }

    public boolean blocked() {
        return decision == Decision.BLOCK;
    }
}
