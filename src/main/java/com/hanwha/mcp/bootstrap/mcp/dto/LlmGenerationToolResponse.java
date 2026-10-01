package com.hanwha.mcp.bootstrap.mcp.dto;

import com.hanwha.mcp.domain.model.LlmGeneration;

public record LlmGenerationToolResponse(String content, String provider, String model) {
	public static LlmGenerationToolResponse from(LlmGeneration generation) {
		return new LlmGenerationToolResponse(generation.content(), generation.provider(), generation.model());
	}
}
