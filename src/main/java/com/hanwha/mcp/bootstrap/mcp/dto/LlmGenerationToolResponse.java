package com.hanwha.mcp.bootstrap.mcp.dto;

import com.hanwha.mcp.domain.model.LlmGeneration;
import com.hanwha.mcp.domain.model.LlmUsage;
import java.util.LinkedHashMap;
import java.util.Map;

public record LlmGenerationToolResponse(String content, String provider, String model, Map<String, Long> usage) {
	public static LlmGenerationToolResponse from(LlmGeneration generation) {
		return new LlmGenerationToolResponse(generation.content(), generation.provider(), generation.model(),
			usageValues(generation.usage()));
	}

	private static Map<String, Long> usageValues(LlmUsage usage) {
		if (usage == null) return Map.of();
		Map<String, Long> values = new LinkedHashMap<>();
		putIfPresent(values, "inputTokens", usage.inputTokens());
		putIfPresent(values, "outputTokens", usage.outputTokens());
		putIfPresent(values, "cachedInputTokens", usage.cachedInputTokens());
		putIfPresent(values, "reasoningTokens", usage.reasoningTokens());
		return Map.copyOf(values);
	}

	private static void putIfPresent(Map<String, Long> values, String name, Long value) {
		if (value != null) values.put(name, value);
	}
}
