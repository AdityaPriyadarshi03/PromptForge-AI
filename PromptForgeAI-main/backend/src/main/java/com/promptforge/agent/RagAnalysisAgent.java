package com.promptforge.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.promptforge.exception.ApiException;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * RAG Analysis Agent: diagnoses retrieval quality for a question — checks whether
 * provided context chunks are relevant and suggests query/document improvements.
 */
@Component
public class RagAnalysisAgent extends AbstractAgent {

    @Override public String type() { return "RAG_ANALYSIS"; }
    @Override public String name() { return "RAG Analysis Agent"; }
    @Override public String description() { return "Analyzes retrieval results and context quality for RAG pipelines."; }

    @Override
    public AgentResult execute(AgentContext ctx) {
        List<Map<String, Object>> trace = new ArrayList<>();
        String question = ctx.str("question");
        if (question == null || question.isBlank()) question = ctx.task();
        if (question == null || question.isBlank()) {
            throw new ApiException(400, "BAD_REQUEST", "task or input.question is required");
        }
        String retrievedContext = ctx.str("context");
        trace(trace, "validate", "Validating retrieval analysis inputs");

        String system = """
                You are a RAG pipeline diagnostician. Analyze the question and retrieved context.
                Return ONLY JSON: {"context_relevance": number(0-1), "missing_information": [string],
                "suggested_queries": [string], "chunking_advice": string, "verdict": string}.
                """;
        String user = "QUESTION:\n" + truncate(question, 3000) + "\n\nRETRIEVED CONTEXT:\n" +
                truncate(retrievedContext, 8000);

        trace(trace, "llm_call", "Analyzing retrieval quality");
        String json = callJson(ctx.openAi(), defaultModel(ctx.openAi(), ctx), system, user, 2000);
        JsonNode node = parseJson(json);
        trace(trace, "parse", "Analysis parsed");

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("context_relevance", node.path("context_relevance").asDouble(-1));
        output.put("missing_information", toStringList(node.path("missing_information")));
        output.put("suggested_queries", toStringList(node.path("suggested_queries")));
        output.put("chunking_advice", node.path("chunking_advice").asText(""));
        output.put("verdict", node.path("verdict").asText(""));
        trace(trace, "complete", "Analysis complete");
        return new AgentResult(output, trace);
    }

    private List<String> toStringList(JsonNode node) {
        List<String> out = new ArrayList<>();
        if (node.isArray()) node.forEach(n -> out.add(n.asText()));
        return out;
    }
}
