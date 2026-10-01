package com.hanwha.mcp.bootstrap.mcp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReadJsonFileToolRequest(
		@NotBlank(message = "relativePath must not be blank")
		@Size(max = 512, message = "relativePath must be at most 512 characters")
		String relativePath) {
}
