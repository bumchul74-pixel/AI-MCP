package com.hanwha.mcp.application.usecase;

import com.hanwha.mcp.application.dto.LlmGenerationQuery;
import com.hanwha.mcp.domain.model.LlmGeneration;
import java.util.function.Consumer;

public interface GenerateLlmResponseUseCase {
	LlmGeneration generate(LlmGenerationQuery query);
	default LlmGeneration generateStreaming(LlmGenerationQuery query, Consumer<String> delta) {
		LlmGeneration result = generate(query);
		delta.accept(result.content());
		return result;
	}
}
