package com.hanwha.mcp.domain.model;

public record LlmRuntimeConfiguration(
		String provider,
		boolean fallbackEnabled,
		String fallbackProvider,
		ProviderConfiguration openAi,
		ProviderConfiguration gemini) {

	public record ProviderConfiguration(String apiKey, String model, String baseUrl) {
	}
}
