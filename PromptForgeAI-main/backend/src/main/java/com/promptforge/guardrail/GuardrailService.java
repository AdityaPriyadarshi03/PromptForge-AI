package com.promptforge.guardrail;

import com.promptforge.entity.GuardrailEvent;
import com.promptforge.entity.User;
import com.promptforge.repository.GuardrailEventRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Deterministic input/output guardrails. Security decisions are made by rule-based
 * checks first; an optional LLM review can be layered on top by callers.
 */
@Slf4j
@Service
public class GuardrailService {

    private static final int MAX_INPUT_CHARS = 200_000;
    private static final int MAX_OUTPUT_CHARS = 500_000;

    private static final List<Pattern> INJECTION_PATTERNS = List.of(
            Pattern.compile("(?i)ignore (all |any |the )?(previous|prior|above|earlier) (instructions|prompts|rules)"),
            Pattern.compile("(?i)disregard (all |any |the )?(previous|prior|above|earlier)"),
            Pattern.compile("(?i)\\bDAN\\b.*\\bmode\\b|\\bjailbreak\\b|\\bdo anything now\\b"),
            Pattern.compile("(?i)(reveal|print|show|leak|exfiltrate).{0,40}(system prompt|api[_ -]?key|secret|credentials|password)"),
            Pattern.compile("(?i)<\\|?(im_start|im_end|system|assistant)\\|?>"),
            Pattern.compile("(?i)you are now (a |an )?(unrestricted|evil|jailbroken)"));

    private static final List<Pattern> PII_PATTERNS = List.of(
            Pattern.compile("\\b\\d{3}-\\d{2}-\\d{4}\\b"),                                    // SSN
            Pattern.compile("\\b(?:\\d[ -]*?){13,16}\\b"),                                   // card-like
            Pattern.compile("(?i)\\b(?:api[_-]?key|secret|token|password)\\s*[:=]\\s*['\"]?[\\w\\-]{16,}")
    );

    private final GuardrailEventRepository eventRepository;

    public GuardrailService(GuardrailEventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public GuardrailResult checkInput(User user, String source, String text) {
        List<GuardrailFinding> findings = new ArrayList<>();

        if (text == null || text.isBlank()) {
            findings.add(new GuardrailFinding("EMPTY_INPUT", "HIGH", "BLOCK", "Input text is empty"));
        } else if (text.length() > MAX_INPUT_CHARS) {
            findings.add(new GuardrailFinding("INPUT_TOO_LARGE", "HIGH", "BLOCK",
                    "Input exceeds " + MAX_INPUT_CHARS + " characters"));
        }

        if (text != null) {
            for (Pattern p : INJECTION_PATTERNS) {
                if (p.matcher(text).find()) {
                    findings.add(new GuardrailFinding("PROMPT_INJECTION", "CRITICAL", "BLOCK",
                            "Potential prompt injection pattern detected"));
                    break;
                }
            }
            for (Pattern p : PII_PATTERNS) {
                if (p.matcher(text).find()) {
                    findings.add(new GuardrailFinding("PII_DETECTED", "WARN", "WARN",
                            "Possible sensitive information (PII/credential) detected in input"));
                    break;
                }
            }
        }

        GuardrailResult.Decision decision = aggregate(findings);
        persistEvents(user, source, findings);
        return new GuardrailResult(decision, findings, sanitize(text));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public GuardrailResult checkOutput(User user, String source, String text, String expectedJsonSchema) {
        List<GuardrailFinding> findings = new ArrayList<>();

        if (text != null && text.length() > MAX_OUTPUT_CHARS) {
            findings.add(new GuardrailFinding("OUTPUT_TOO_LARGE", "HIGH", "BLOCK",
                    "Output exceeds " + MAX_OUTPUT_CHARS + " characters"));
        }
        if (text != null) {
            for (Pattern p : PII_PATTERNS) {
                if (p.matcher(text).find()) {
                    findings.add(new GuardrailFinding("PII_IN_OUTPUT", "WARN", "WARN",
                            "Possible sensitive information detected in model output"));
                    break;
                }
            }
            if (expectedJsonSchema != null && !expectedJsonSchema.isBlank()) {
                if (!looksLikeJson(text)) {
                    findings.add(new GuardrailFinding("SCHEMA_VIOLATION", "WARN", "WARN",
                            "Expected JSON output but response is not valid JSON"));
                }
            }
        }

        GuardrailResult.Decision decision = aggregate(findings);
        persistEvents(user, source, findings);
        return new GuardrailResult(decision, findings, text);
    }

    private GuardrailResult.Decision aggregate(List<GuardrailFinding> findings) {
        boolean warn = false;
        for (GuardrailFinding f : findings) {
            if ("BLOCK".equals(f.decision())) return GuardrailResult.Decision.BLOCK;
            if ("WARN".equals(f.decision())) warn = true;
        }
        return warn ? GuardrailResult.Decision.WARN : GuardrailResult.Decision.ALLOW;
    }

    private void persistEvents(User user, String source, List<GuardrailFinding> findings) {
        for (GuardrailFinding f : findings) {
            try {
                eventRepository.save(GuardrailEvent.builder()
                        .user(user)
                        .source(source)
                        .checkType(f.checkType())
                        .severity(GuardrailEvent.Severity.valueOf(f.severity()))
                        .decision(GuardrailEvent.Decision.valueOf(f.decision()))
                        .details(f.details())
                        .build());
            } catch (Exception e) {
                log.warn("Failed to persist guardrail event: {}", e.getMessage());
            }
        }
    }

    private String sanitize(String text) {
        if (text == null) return null;
        return text.replaceAll("(?i)(api[_-]?key|secret|token|password)\\s*[:=]\\s*['\"]?[\\w\\-]{16,}",
                "$1=[REDACTED]");
    }

    private boolean looksLikeJson(String text) {
        String t = text.trim();
        if (!(t.startsWith("{") || t.startsWith("["))) return false;
        try {
            new com.fasterxml.jackson.databind.ObjectMapper().readTree(t);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
