package com.promptforge.evaluation;

import java.util.*;
import java.util.regex.Pattern;

/**
 * Deterministic, explainable heuristic metrics. Scores are normalized to [0,1]
 * where higher is better (except latency/tokens which are informational).
 * These are heuristic estimates, not validated ground truth.
 */
public final class HeuristicMetrics {

    private HeuristicMetrics() {}

    private static final Pattern WORD = Pattern.compile("[a-zA-Z0-9]+");
    private static final Set<String> STOP = Set.of("the", "a", "an", "is", "are", "was", "were", "be",
            "to", "of", "and", "or", "in", "on", "for", "with", "that", "this", "it", "as", "at", "by");

    public record MetricScore(double score, String explanation) {}

    static Set<String> tokens(String text) {
        if (text == null) return Set.of();
        Set<String> out = new HashSet<>();
        var m = WORD.matcher(text.toLowerCase());
        while (m.find()) {
            String w = m.group();
            if (w.length() > 2 && !STOP.contains(w)) out.add(w);
        }
        return out;
    }

    /** Jaccard similarity of content words between two texts. */
    public static double jaccard(String a, String b) {
        Set<String> ta = tokens(a), tb = tokens(b);
        if (ta.isEmpty() || tb.isEmpty()) return 0.0;
        Set<String> inter = new HashSet<>(ta);
        inter.retainAll(tb);
        Set<String> union = new HashSet<>(ta);
        union.addAll(tb);
        return union.isEmpty() ? 0.0 : (double) inter.size() / union.size();
    }

    /** Relevance of answer to the question/input. */
    public static MetricScore answerRelevance(String input, String answer) {
        double s = jaccard(input, answer);
        // Bonus for reasonable length
        if (answer != null && answer.length() > 500) s = Math.min(1.0, s + 0.05);
        return new MetricScore(round(s), explain("answer_relevance", s,
                "Word-overlap (Jaccard) similarity between input and answer: %.2f".formatted(s)));
    }

    /** Faithfulness: fraction of answer content words supported by context. */
    public static MetricScore faithfulness(String context, String answer) {
        if (context == null || context.isBlank()) {
            return new MetricScore(-1, "No context provided; faithfulness not computable");
        }
        Set<String> ans = tokens(answer);
        Set<String> ctx = tokens(context);
        if (ans.isEmpty()) return new MetricScore(0, "Empty answer");
        long supported = ans.stream().filter(ctx::contains).count();
        double s = (double) supported / ans.size();
        return new MetricScore(round(s), explain("faithfulness", s,
                "%d/%d answer terms found in retrieved context (%.0f%%)".formatted(supported, ans.size(), s * 100)));
    }

    /** Hallucination indicator: 1 - faithfulness when context exists; else unknown (-1). */
    public static MetricScore hallucinationRisk(String context, String answer) {
        if (context == null || context.isBlank()) {
            return new MetricScore(-1, "No context provided; hallucination risk not computable");
        }
        MetricScore f = faithfulness(context, answer);
        double risk = 1.0 - f.score();
        return new MetricScore(round(risk), explain("hallucination_risk", risk,
                "Inverted faithfulness heuristic: %.0f%% of answer terms unsupported by context".formatted(risk * 100)));
    }

    /** Context relevance: overlap between retrieved context and the input question. */
    public static MetricScore contextRelevance(String input, String context) {
        if (context == null || context.isBlank()) {
            return new MetricScore(-1, "No context provided");
        }
        double s = jaccard(input, context);
        return new MetricScore(round(s), explain("context_relevance", s,
                "Word-overlap between question and context: %.2f".formatted(s)));
    }

    /** Completeness vs expected output when available. */
    public static MetricScore completeness(String expected, String answer) {
        if (expected == null || expected.isBlank()) {
            return new MetricScore(-1, "No expected output provided; completeness not computable");
        }
        double sim = jaccard(expected, answer);
        double lenRatio = Math.min(1.0, answer == null ? 0 : answer.length() / (double) Math.max(1, expected.length()));
        double s = 0.7 * sim + 0.3 * lenRatio;
        return new MetricScore(round(s), explain("completeness", s,
                "Similarity to expected output %.2f, length ratio %.2f".formatted(sim, lenRatio)));
    }

    /** JSON schema/validity check for structured outputs. */
    public static MetricScore jsonValidity(String answer) {
        if (answer == null) return new MetricScore(0, "Empty output");
        String t = answer.trim();
        if (!(t.startsWith("{") || t.startsWith("["))) {
            return new MetricScore(0, "Output is not JSON");
        }
        try {
            new com.fasterxml.jackson.databind.ObjectMapper().readTree(t);
            return new MetricScore(1, "Output is valid JSON");
        } catch (Exception e) {
            return new MetricScore(0, "Output is malformed JSON: " + e.getMessage());
        }
    }

    /** Informational metrics: raw latency and token counts (score field carries raw value). */
    public static MetricScore latency(long latencyMs) {
        return new MetricScore(latencyMs, "Response latency in milliseconds (informational)");
    }

    public static MetricScore tokens(int promptTokens, int completionTokens) {
        return new MetricScore(promptTokens + completionTokens,
                "Total tokens used: %d prompt + %d completion".formatted(promptTokens, completionTokens));
    }

    private static double round(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }

    private static String explain(String metric, double score, String detail) {
        return metric + " score=" + round(score) + " — " + detail;
    }
}
