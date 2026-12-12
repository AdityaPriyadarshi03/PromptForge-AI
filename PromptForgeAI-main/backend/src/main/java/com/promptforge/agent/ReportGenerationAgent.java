package com.promptforge.agent;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Report Generation Agent: produces a structured Markdown/JSON report from
 * supplied evaluation or experiment data.
 */
@Component
public class ReportGenerationAgent extends AbstractAgent {

    @Override public String type() { return "REPORT_GENERATOR"; }
    @Override public String name() { return "Report Generation Agent"; }
    @Override public String description() { return "Generates executive summaries and Markdown reports from experiment data."; }

    @Override
    public AgentResult execute(AgentContext ctx) {
        List<Map<String, Object>> trace = new ArrayList<>();
        String data = ctx.str("data");
        if (data == null || data.isBlank()) data = ctx.task();
        String format = ctx.str("format") != null ? ctx.str("format") : "markdown";
        trace(trace, "validate", "Validating report inputs");

        String system = """
                You are a technical report writer for AI/LLM engineering teams.
                Produce a professional report. Return ONLY JSON:
                {"title": string, "summary": string, "sections": [{"heading": string, "body": string}],
                "key_findings": [string], "recommendations": [string], "markdown": string}.
                The "markdown" field must contain the full report in Markdown.
                """;
        String user = "DATA:\n" + truncate(data, 16000) + "\n\nFORMAT: " + format;

        trace(trace, "llm_call", "Generating report with " + defaultModel(ctx.openAi(), ctx));
        String json = callJson(ctx.openAi(), defaultModel(ctx.openAi(), ctx), system, user, 6000);
        JsonNode node = parseJson(json);
        trace(trace, "parse", "Report structured output parsed");

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("title", node.path("title").asText("Report"));
        output.put("summary", node.path("summary").asText(""));
        output.put("key_findings", toStringList(node.path("key_findings")));
        output.put("recommendations", toStringList(node.path("recommendations")));
        output.put("markdown", node.path("markdown").asText(""));
        trace(trace, "complete", "Report generated");
        return new AgentResult(output, trace);
    }

    private List<String> toStringList(JsonNode node) {
        List<String> out = new ArrayList<>();
        if (node.isArray()) node.forEach(n -> out.add(n.asText()));
        return out;
    }
}
