package com.hanwha.mcp.bootstrap.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hanwha.mcp.common.exception.InvalidMcpInputException;
import com.hanwha.mcp.domain.model.LlmGeneration;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

class LlmGenerationMcpAdapterTest {

	@Test
	void exposesStructuredGenerationResultAndMetrics() {
		var registry = new SimpleMeterRegistry();
		var adapter = new LlmGenerationMcpAdapter(
			query -> new LlmGeneration("generated", "openai", "gpt-test"),
			Validation.buildDefaultValidatorFactory().getValidator(), registry);

		var response = adapter.generate("question", "reference");

		assertThat(response.content()).isEqualTo("generated");
		assertThat(response.provider()).isEqualTo("openai");
		assertThat(response.model()).isEqualTo("gpt-test");
		assertThat(registry.counter("mcp.tool.invocation.count", "tool", "generate_llm_response").count())
			.isEqualTo(1.0);
	}

	@Test
	void rejectsBlankPromptWithoutExposingItsValue() {
		var registry = new SimpleMeterRegistry();
		var adapter = new LlmGenerationMcpAdapter(
			query -> new LlmGeneration("unused", "gemini", "unused"),
			Validation.buildDefaultValidatorFactory().getValidator(), registry);

		assertThatThrownBy(() -> adapter.generate(" ", null))
			.isInstanceOf(InvalidMcpInputException.class)
			.hasMessageContaining("prompt is required");
		assertThat(registry.counter("mcp.tool.failure.count", "tool", "generate_llm_response").count())
			.isEqualTo(1.0);
	}
}
