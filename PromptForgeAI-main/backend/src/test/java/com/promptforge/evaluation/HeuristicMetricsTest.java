package com.promptforge.evaluation;

import com.promptforge.evaluation.HeuristicMetrics.MetricScore;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HeuristicMetricsTest {

    @Test
    void answerRelevanceHighForRelatedText() {
        MetricScore s = HeuristicMetrics.answerRelevance(
                "What is the capital of France?", "The capital of France is Paris, known for the Eiffel Tower.");
        assertTrue(s.score() > 0.1);
    }

    @Test
    void faithfulnessDetectsUnsupportedClaims() {
        MetricScore supported = HeuristicMetrics.faithfulness(
                "Paris is the capital of France.", "Paris is the capital of France.");
        assertEquals(1.0, supported.score(), 0.01);

        MetricScore unsupported = HeuristicMetrics.faithfulness(
                "Paris is the capital of France.", "The moon is made of green cheese and dragons live there.");
        assertTrue(unsupported.score() < 0.5);
    }

    @Test
    void faithfulnessUnknownWithoutContext() {
        MetricScore s = HeuristicMetrics.faithfulness(null, "some answer");
        assertEquals(-1, s.score());
    }

    @Test
    void hallucinationRiskInvertsFaithfulness() {
        MetricScore low = HeuristicMetrics.hallucinationRisk(
                "The sky is blue.", "The sky is blue.");
        assertEquals(0.0, low.score(), 0.01);

        MetricScore high = HeuristicMetrics.hallucinationRisk(
                "The sky is blue.", "Quantum computers eat spaghetti.");
        assertTrue(high.score() > 0.5);
    }

    @Test
    void jsonValidity() {
        assertEquals(1.0, HeuristicMetrics.jsonValidity("{\"a\": 1}").score());
        assertEquals(0.0, HeuristicMetrics.jsonValidity("not json").score());
        assertEquals(0.0, HeuristicMetrics.jsonValidity("{bad").score());
    }

    @Test
    void completenessUsesExpectedOutput() {
        MetricScore s = HeuristicMetrics.completeness("The answer is 42.", "The answer is 42.");
        assertTrue(s.score() > 0.5);
        MetricScore none = HeuristicMetrics.completeness(null, "anything");
        assertEquals(-1, none.score());
    }
}
