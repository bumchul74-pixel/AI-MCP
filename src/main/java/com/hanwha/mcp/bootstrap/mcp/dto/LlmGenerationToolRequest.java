package com.hanwha.mcp.bootstrap.mcp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LlmGenerationToolRequest(
		@NotBlank(message = "prompt is required")
		@Size(max = 16000, message = "prompt must not exceed 16000 characters")
		String prompt,
		@Size(max = 120000, message = "context must not exceed 120000 characters")
		String context) {
}
