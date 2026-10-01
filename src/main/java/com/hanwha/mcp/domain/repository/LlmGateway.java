package com.hanwha.mcp.domain.repository;

import com.hanwha.mcp.domain.model.LlmGeneration;

public interface LlmGateway {
	LlmGeneration generate(String prompt, String context);
}
