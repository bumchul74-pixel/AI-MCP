package com.hanwha.mcp.bootstrap.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "mcp.llm.openai")
public record OpenAiLlmProperties(String apiKey, String model, String baseUrl) {
}
