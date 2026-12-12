package com.promptforge.prompt;

import com.promptforge.exception.ApiException;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Renders prompt templates containing {{variable}} placeholders and validates
 * that all required variables are supplied.
 */
public final class PromptRenderer {

    private static final Pattern VAR_PATTERN = Pattern.compile("\\{\\{\\s*([a-zA-Z_][a-zA-Z0-9_]*)\\s*}}");

    private PromptRenderer() {}

    public static Set<String> extractVariables(String template) {
        Set<String> vars = new LinkedHashSet<>();
        if (template == null) return vars;
        Matcher m = VAR_PATTERN.matcher(template);
        while (m.find()) {
            vars.add(m.group(1));
        }
        return vars;
    }

    /** Render template with provided values. Missing variables cause a 400 unless defaulted. */
    public static String render(String template, Map<String, String> variables) {
        if (template == null) return null;
        Map<String, String> vars = variables == null ? Map.of() : variables;
        Matcher m = VAR_PATTERN.matcher(template);
        StringBuilder sb = new StringBuilder();
        Set<String> missing = new LinkedHashSet<>();
        while (m.find()) {
            String name = m.group(1);
            String value = vars.get(name);
            if (value == null) {
                missing.add(name);
                value = "";
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(value));
        }
        m.appendTail(sb);
        if (!missing.isEmpty()) {
            throw ApiException.badRequest("Missing required prompt variables: " + String.join(", ", missing));
        }
        return sb.toString();
    }

    /** Validate provided variables against declared template variables. Returns missing names. */
    public static List<String> missingVariables(String template, Map<String, String> provided) {
        Set<String> required = extractVariables(template);
        Map<String, String> vars = provided == null ? Map.of() : provided;
        return required.stream().filter(v -> vars.get(v) == null || vars.get(v).isBlank()).toList();
    }

    /** Validate variable names are legal identifiers. */
    public static void validateVariableNames(Set<String> names) {
        for (String n : names) {
            if (!n.matches("[a-zA-Z_][a-zA-Z0-9_]*")) {
                throw ApiException.badRequest("Invalid variable name: " + n);
            }
        }
    }
}
