package com.promptforge.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.openai")
public record OpenAiProperties(String apiKey, String baseUrl, String defaultModel,
                               String embeddingModel, long timeoutMs, int maxRetries) {
}
