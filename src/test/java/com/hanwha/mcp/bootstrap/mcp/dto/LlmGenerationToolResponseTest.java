package com.hanwha.mcp.bootstrap.mcp.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.hanwha.mcp.domain.model.LlmGeneration;
import com.hanwha.mcp.domain.model.LlmUsage;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class LlmGenerationToolResponseTest {
	@Test
	void omitsUnavailableUsageCountersWithoutInventingZeroValues() {
		var response = LlmGenerationToolResponse.from(
			new LlmGeneration("generated", "gemini", "gemini-test",
				new LlmUsage(100L, 20L, null, null)));
		var json = new ObjectMapper().valueToTree(response);

		assertThat(response.usage()).isEqualTo(Map.of("inputTokens", 100L, "outputTokens", 20L));
		assertThat(json.path("usage").has("cachedInputTokens")).isFalse();
		assertThat(json.path("usage").has("reasoningTokens")).isFalse();
	}

	@Test
	void keepsKnownCountersAndUsesEmptyUsageWhenProviderReturnsNone() {
		var response = LlmGenerationToolResponse.from(
			new LlmGeneration("generated", "openai", "gpt-test",
				new LlmUsage(100L, 20L, 5L, 3L)));
		assertThat(response.usage()).containsEntry("cachedInputTokens", 5L)
			.containsEntry("reasoningTokens", 3L);
		assertThat(LlmGenerationToolResponse.from(
			new LlmGeneration("generated", "openai", "gpt-test")).usage()).isEmpty();
	}
}
