package com.promptforge.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.promptforge.config.OpenAiProperties;
import com.promptforge.exception.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Thin, testable OpenAI REST client. Uses RestClient with explicit timeouts and
 * bounded retries for transient failures. Never logs the API key.
 */
@Slf4j
@Service
public class OpenAiClient {

    private final RestClient restClient;
    private final OpenAiProperties properties;
    private final ObjectMapper objectMapper;

    public OpenAiClient(OpenAiProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(properties.timeoutMs()))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofMillis(properties.timeoutMs()));

        this.restClient = RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(factory)
                .defaultHeader("Authorization", "Bearer " + properties.apiKey())
                .defaultHeader("Content-Type", "application/json")
                .build();
    }

    public boolean isConfigured() {
        return properties.apiKey() != null && !properties.apiKey().isBlank();
    }

    public String defaultModel() {
        return properties.defaultModel();
    }

    public String embeddingModel() {
        return properties.embeddingModel();
    }

    public record ChatResult(String content, Integer promptTokens, Integer completionTokens,
                             Long latencyMs, String finishReason) {}

    public record EmbeddingResult(List<float[]> embeddings, Integer totalTokens, Long latencyMs) {}

    /**
     * Chat completion. systemPrompt may be null. jsonMode requests a JSON object response
     * (requires a model that supports structured outputs).
     */
    public ChatResult chat(String model, String systemPrompt, String userPrompt,
                           Double temperature, Integer maxTokens, boolean jsonMode) {
        requireConfigured();
        ObjectNode request = objectMapper.createObjectNode();
        request.put("model", model);
        ArrayNode messages = request.putArray("messages");
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            messages.addObject().put("role", "system").put("content", systemPrompt);
        }
        messages.addObject().put("role", "user").put("content", userPrompt);
        if (temperature != null) {
            request.put("temperature", temperature);
        }
        if (maxTokens != null) {
            // gpt-5*/o* models require max_completion_tokens; older models use max_tokens.
            if (model.startsWith("gpt-5") || model.startsWith("o")) {
                request.put("max_completion_tokens", maxTokens);
            } else {
                request.put("max_tokens", maxTokens);
            }
        }
        if (jsonMode) {
            request.putObject("response_format").put("type", "json_object");
        }
        request.put("stream", false);

        long start = System.currentTimeMillis();
        JsonNode response = executeWithRetry("/chat/completions", request);
        long latency = System.currentTimeMillis() - start;

        JsonNode choice = response.path("choices").path(0);
        String content = choice.path("message").path("content").asText("");
        JsonNode usage = response.path("usage");
        return new ChatResult(
                content,
                usage.path("prompt_tokens").isInt() ? usage.path("prompt_tokens").asInt() : null,
                usage.path("completion_tokens").isInt() ? usage.path("completion_tokens").asInt() : null,
                latency,
                choice.path("finish_reason").asText(null));
    }

    /** Batch embedding generation. */
    public EmbeddingResult embed(List<String> inputs) {
        requireConfigured();
        ObjectNode request = objectMapper.createObjectNode();
        request.put("model", properties.embeddingModel());
        ArrayNode arr = request.putArray("input");
        inputs.forEach(arr::add);

        long start = System.currentTimeMillis();
        JsonNode response = executeWithRetry("/embeddings", request);
        long latency = System.currentTimeMillis() - start;

        List<float[]> embeddings = new ArrayList<>();
        for (JsonNode d : response.path("data")) {
            JsonNode emb = d.path("embedding");
            float[] vector = new float[emb.size()];
            for (int i = 0; i < emb.size(); i++) {
                vector[i] = (float) emb.get(i).asDouble();
            }
            embeddings.add(vector);
        }
        Integer totalTokens = response.path("usage").path("total_tokens").isInt()
                ? response.path("usage").path("total_tokens").asInt() : null;
        return new EmbeddingResult(embeddings, totalTokens, latency);
    }

    private JsonNode executeWithRetry(String path, JsonNode body) {
        int attempts = Math.max(1, properties.maxRetries() + 1);
        Exception last = null;
        for (int i = 0; i < attempts; i++) {
            try {
                return restClient.post()
                        .uri(path)
                        .body(body.toString())
                        .exchange((req, res) -> {
                            HttpStatusCode status = res.getStatusCode();
                            String respBody = new String(res.getBody().readAllBytes());
                            if (status.is2xxSuccessful()) {
                                return objectMapper.readTree(respBody);
                            }
                            throw OpenAiApiException.of(status.value(), respBody);
                        });
            } catch (OpenAiApiException e) {
                last = e;
                if (!e.isRetryable() || i == attempts - 1) {
                    throw toApiException(e);
                }
            } catch (Exception e) {
                last = e;
                if (i == attempts - 1) {
                    log.warn("OpenAI request failed after {} attempts: {}", attempts,
                            sanitize(e.getMessage()));
                    throw ApiException.upstream("OpenAI request failed: " + describeFailure(e));
                }
            }
            try {
                Thread.sleep(400L * (i + 1));
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                throw ApiException.upstream("OpenAI request interrupted");
            }
        }
        throw ApiException.upstream("OpenAI request failed: " + describeFailure(last));
    }

    private ApiException toApiException(OpenAiApiException e) {
        String msg = sanitize(e.getSafeMessage());
        return switch (e.httpStatus()) {
            case 401, 403 -> ApiException.upstream("OpenAI authentication failed — check OPENAI_API_KEY: " + msg);
            case 402 -> ApiException.upstream("OpenAI account has insufficient credits or quota: " + msg);
            case 429 -> ApiException.upstream("OpenAI rate limit exceeded — retry later: " + msg);
            case 400, 404, 422 -> ApiException.upstream("OpenAI rejected the request (model/parameters): " + msg);
            default -> ApiException.upstream("OpenAI request failed (HTTP " + e.httpStatus() + "): " + msg);
        };
    }

    /** Classify transport-level failures (timeouts, DNS, connection resets). */
    private String describeFailure(Exception e) {
        Throwable cause = e;
        while (cause != null) {
            if (cause instanceof java.net.http.HttpTimeoutException
                    || cause instanceof java.net.SocketTimeoutException) {
                return "request timed out after " + properties.timeoutMs() + "ms";
            }
            cause = cause.getCause();
        }
        if (e instanceof org.springframework.web.client.ResourceAccessException) {
            return "could not reach OpenAI (" + sanitize(e.getMessage()) + ")";
        }
        return sanitize(e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
    }

    /** Remove the API key from any string before it reaches logs or responses. */
    private String sanitize(String message) {
        if (message == null) return "unknown error";
        String key = properties.apiKey();
        if (key != null && !key.isBlank() && key.length() >= 8) {
            message = message.replace(key, "***");
            // OpenAI echoes key prefixes like "sk-...abcd" — mask those too
            message = message.replaceAll("sk-[A-Za-z0-9_\\-]{8,}", "sk-***");
        }
        return message.length() > 300 ? message.substring(0, 300) : message;
    }

    private void requireConfigured() {
        if (!isConfigured()) {
            throw ApiException.unprocessable("OPENAI_API_KEY is not configured on the server");
        }
    }

    /** Sanitized OpenAI error carrying retryability. */
    static class OpenAiApiException extends RuntimeException {
        private final int httpStatus;

        OpenAiApiException(int httpStatus, String safeMessage) {
            super(safeMessage);
            this.httpStatus = httpStatus;
        }

        int httpStatus() {
            return httpStatus;
        }

        boolean isRetryable() {
            return httpStatus == 429 || httpStatus >= 500;
        }

        String getSafeMessage() {
            return getMessage();
        }

        static OpenAiApiException of(int status, String body) {
            String message = "HTTP " + status;
            try {
                JsonNode err = new ObjectMapper().readTree(body).path("error");
                if (err.hasNonNull("message")) {
                    message = err.get("message").asText();
                }
            } catch (Exception ignored) {
                // keep generic message; never echo raw upstream body
            }
            // Never leak request details or keys in the surfaced message.
            String clean = message.length() > 300 ? message.substring(0, 300) : message;
            return new OpenAiApiException(status, clean);
        }
    }
}
