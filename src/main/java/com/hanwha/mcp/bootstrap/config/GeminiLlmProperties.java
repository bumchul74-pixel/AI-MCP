package com.hanwha.mcp.bootstrap.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "mcp.llm.gemini")
public record GeminiLlmProperties(String apiKey, String model, String baseUrl) {
}
