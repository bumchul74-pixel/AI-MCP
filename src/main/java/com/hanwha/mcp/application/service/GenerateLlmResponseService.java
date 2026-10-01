package com.hanwha.mcp.application.service;

import com.hanwha.mcp.application.dto.LlmGenerationQuery;
import com.hanwha.mcp.application.usecase.GenerateLlmResponseUseCase;
import com.hanwha.mcp.domain.model.LlmGeneration;
import com.hanwha.mcp.domain.repository.LlmGateway;

public class GenerateLlmResponseService implements GenerateLlmResponseUseCase {
	private static final int MAX_PROMPT_LENGTH = 16_000;
	private static final int MAX_CONTEXT_LENGTH = 120_000;

	private final LlmGateway gateway;

	public GenerateLlmResponseService(LlmGateway gateway) {
		this.gateway = gateway;
	}

	@Override
	public LlmGeneration generate(LlmGenerationQuery query) {
		if (query == null || query.prompt() == null || query.prompt().isBlank()) {
			throw new IllegalArgumentException("prompt is required");
		}
		if (query.prompt().length() > MAX_PROMPT_LENGTH) {
			throw new IllegalArgumentException("prompt must not exceed 16000 characters");
		}
		String context = query.context() == null ? "" : query.context();
		if (context.length() > MAX_CONTEXT_LENGTH) {
			throw new IllegalArgumentException("context must not exceed 120000 characters");
		}
		return this.gateway.generate(query.prompt(), context);
	}
}
