package com.promptforge.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promptforge.config.OpenAiProperties;
import com.promptforge.exception.ApiException;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OpenAiClientTest {

    private MockWebServer server;
    private OpenAiClient client;

    @BeforeEach
    void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
        OpenAiProperties props = new OpenAiProperties("test-key",
                server.url("/v1").toString().replaceAll("/$", ""),
                "gpt-5.4-mini", "text-embedding-3-small", 5000, 1);
        client = new OpenAiClient(props, new ObjectMapper());
    }

    @AfterEach
    void tearDown() throws IOException {
        server.close();
    }

    @Test
    void chatCompletionParsesResponse() {
        server.enqueue(new MockResponse()
                .setResponseCode(200)
                .setBody("""
                        {"choices":[{"message":{"role":"assistant","content":"Hello there"},
                        "finish_reason":"stop"}],
                        "usage":{"prompt_tokens":10,"completion_tokens":5,"total_tokens":15}}
                        """));

        OpenAiClient.ChatResult result = client.chat("gpt-5.4-mini", "sys", "hi", 0.5, 100, false);
        assertEquals("Hello there", result.content());
        assertEquals(10, result.promptTokens());
        assertEquals(5, result.completionTokens());
        assertEquals("stop", result.finishReason());
        assertTrue(result.latencyMs() >= 0);
    }

    @Test
    void chatSendsJsonModeAndMaxCompletionTokensForGpt5() throws InterruptedException {
        server.enqueue(new MockResponse().setResponseCode(200)
                .setBody("{\"choices\":[{\"message\":{\"content\":\"{}\"}}],\"usage\":{\"prompt_tokens\":1,\"completion_tokens\":1}}"));
        client.chat("gpt-5.4-mini", null, "hi", null, 50, true);
        String body = server.takeRequest().getBody().readUtf8();
        assertTrue(body.contains("max_completion_tokens"));
        assertTrue(body.contains("json_object"));
    }

    @Test
    void chatUsesMaxTokensForLegacyModels() throws InterruptedException {
        server.enqueue(new MockResponse().setResponseCode(200)
                .setBody("{\"choices\":[{\"message\":{\"content\":\"ok\"}}],\"usage\":{}}"));
        client.chat("gpt-4o-mini", null, "hi", null, 50, false);
        String body = server.takeRequest().getBody().readUtf8();
        assertTrue(body.contains("max_tokens"));
        assertFalse(body.contains("max_completion_tokens"));
    }

    @Test
    void embeddingsParseVectors() {
        server.enqueue(new MockResponse().setResponseCode(200)
                .setBody("""
                        {"data":[{"embedding":[0.1,0.2,0.3]},{"embedding":[0.4,0.5,0.6]}],
                        "usage":{"total_tokens":8}}
                        """));
        OpenAiClient.EmbeddingResult result = client.embed(List.of("a", "b"));
        assertEquals(2, result.embeddings().size());
        assertEquals(3, result.embeddings().get(0).length);
        assertEquals(0.2f, result.embeddings().get(0)[1], 0.001);
        assertEquals(8, result.totalTokens());
    }

    @Test
    void upstreamErrorSurfacesAsApiException() {
        server.enqueue(new MockResponse().setResponseCode(400)
                .setBody("{\"error\":{\"message\":\"bad request\"}}"));
        ApiException ex = assertThrows(ApiException.class,
                () -> client.chat("gpt-5.4-mini", null, "hi", null, null, false));
        assertEquals(502, ex.getStatus());
        assertTrue(ex.getMessage().contains("bad request"));
    }

    @Test
    void retriesOnRateLimit() {
        server.enqueue(new MockResponse().setResponseCode(429)
                .setBody("{\"error\":{\"message\":\"rate limited\"}}"));
        server.enqueue(new MockResponse().setResponseCode(200)
                .setBody("{\"choices\":[{\"message\":{\"content\":\"ok\"}}],\"usage\":{}}"));
        OpenAiClient.ChatResult r = client.chat("gpt-5.4-mini", null, "hi", null, null, false);
        assertEquals("ok", r.content());
        assertEquals(2, server.getRequestCount());
    }

    @Test
    void invalidApiKeySurfacesClearErrorWithoutRetry() {
        server.enqueue(new MockResponse().setResponseCode(401)
                .setBody("{\"error\":{\"message\":\"Incorrect API key provided: test-key\"}}"));
        ApiException ex = assertThrows(ApiException.class,
                () -> client.chat("gpt-5.4-mini", null, "hi", null, null, false));
        assertEquals(502, ex.getStatus());
        assertTrue(ex.getMessage().contains("authentication failed"));
        // 401 is not retryable and the key must never appear in the surfaced message
        assertEquals(1, server.getRequestCount());
        assertFalse(ex.getMessage().contains("test-key"));
    }

    @Test
    void insufficientCreditsSurfaced() {
        server.enqueue(new MockResponse().setResponseCode(429)
                .setBody("{\"error\":{\"code\":\"insufficient_quota\",\"message\":\"You exceeded your current quota\"}}"));
        server.enqueue(new MockResponse().setResponseCode(429)
                .setBody("{\"error\":{\"code\":\"insufficient_quota\",\"message\":\"You exceeded your current quota\"}}"));
        ApiException ex = assertThrows(ApiException.class,
                () -> client.chat("gpt-5.4-mini", null, "hi", null, null, false));
        assertTrue(ex.getMessage().contains("rate limit"));
    }

    @Test
    void timeoutSurfacesClearError() {
        OpenAiProperties fastProps = new OpenAiProperties("test-key",
                server.url("/v1").toString().replaceAll("/$", ""),
                "gpt-5.4-mini", "text-embedding-3-small", 200, 0);
        OpenAiClient fastClient = new OpenAiClient(fastProps, new ObjectMapper());
        server.enqueue(new MockResponse().setResponseCode(200)
                .setBody("{\"choices\":[{\"message\":{\"content\":\"late\"}}]}")
                .setHeadersDelay(2, java.util.concurrent.TimeUnit.SECONDS)
                .setBodyDelay(2, java.util.concurrent.TimeUnit.SECONDS));
        ApiException ex = assertThrows(ApiException.class,
                () -> fastClient.chat("gpt-5.4-mini", null, "hi", null, null, false));
        assertTrue(ex.getMessage().toLowerCase().contains("timed out")
                || ex.getMessage().toLowerCase().contains("timeout"));
    }

    @Test
    void unconfiguredClientRejectsCalls() {
        OpenAiProperties props = new OpenAiProperties("", "http://localhost", "m", "e", 1000, 0);
        OpenAiClient unconfigured = new OpenAiClient(props, new ObjectMapper());
        assertFalse(unconfigured.isConfigured());
        ApiException ex = assertThrows(ApiException.class,
                () -> unconfigured.chat("m", null, "hi", null, null, false));
        assertEquals(422, ex.getStatus());
    }
}
