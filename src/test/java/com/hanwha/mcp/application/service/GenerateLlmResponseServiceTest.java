package com.hanwha.mcp.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hanwha.mcp.application.dto.LlmGenerationQuery;
import com.hanwha.mcp.domain.model.LlmGeneration;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class GenerateLlmResponseServiceTest {

	@Test
	void delegatesValidatedPromptAndContextToGateway() {
		var capturedContext = new AtomicReference<String>();
		var service = new GenerateLlmResponseService((prompt, context) -> {
			capturedContext.set(context);
			return new LlmGeneration("answer", "gemini", "gemini-test");
		});

		var result = service.generate(new LlmGenerationQuery("question", null));

		assertThat(result.content()).isEqualTo("answer");
		assertThat(capturedContext).hasValue("");
	}

	@Test
	void rejectsBlankPromptBeforeCallingGateway() {
		var service = new GenerateLlmResponseService((prompt, context) -> {
			throw new AssertionError("gateway must not be called");
		});

		assertThatThrownBy(() -> service.generate(new LlmGenerationQuery(" ", "context")))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("prompt is required");
	}
}
