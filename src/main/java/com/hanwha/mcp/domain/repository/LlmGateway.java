package com.hanwha.mcp.domain.repository;

import com.hanwha.mcp.domain.model.LlmGeneration;
import java.util.function.Consumer;

public interface LlmGateway {
	LlmGeneration generate(String prompt, String context);
	default LlmGeneration generateStreaming(String prompt, String context, Consumer<String> delta) {
		LlmGeneration result = generate(prompt, context);
		delta.accept(result.content());
		return result;
	}
}
