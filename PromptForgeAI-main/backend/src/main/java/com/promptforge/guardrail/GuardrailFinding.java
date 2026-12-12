package com.promptforge.guardrail;

public record GuardrailFinding(String checkType, String severity, String decision, String details) {}
