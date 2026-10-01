package com.hanwha.mcp.application.usecase;

import com.hanwha.mcp.application.dto.LlmGenerationQuery;
import com.hanwha.mcp.domain.model.LlmGeneration;

public interface GenerateLlmResponseUseCase {
	LlmGeneration generate(LlmGenerationQuery query);
}
