package com.promptforge.prompt;

import com.promptforge.exception.ApiException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PromptRendererTest {

    @Test
    void extractsVariables() {
        Set<String> vars = PromptRenderer.extractVariables("Hello {{name}}, you work at {{company}} in {{city}}.");
        assertEquals(Set.of("name", "company", "city"), vars);
    }

    @Test
    void rendersVariables() {
        String out = PromptRenderer.render("Hello {{name}}", Map.of("name", "Alice"));
        assertEquals("Hello Alice", out);
    }

    @Test
    void throwsOnMissingVariable() {
        ApiException ex = assertThrows(ApiException.class,
                () -> PromptRenderer.render("Hi {{name}}", Map.of()));
        assertTrue(ex.getMessage().contains("name"));
    }

    @Test
    void missingVariablesDetection() {
        List<String> missing = PromptRenderer.missingVariables("{{a}} {{b}} {{c}}",
                Map.of("a", "1", "c", "3"));
        assertEquals(List.of("b"), missing);
    }

    @Test
    void repeatedVariableCountedOnce() {
        Set<String> vars = PromptRenderer.extractVariables("{{x}} and {{x}} again {{y}}");
        assertEquals(Set.of("x", "y"), vars);
    }
}
