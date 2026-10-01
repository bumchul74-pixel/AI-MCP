package com.hanwha.mcp.bootstrap.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "mcp.llm")
public record LlmRoutingProperties(
		String provider,
		boolean fallbackEnabled,
		String fallbackProvider) {
}
