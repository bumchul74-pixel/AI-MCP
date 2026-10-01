package com.hanwha.mcp.bootstrap.mcp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record WriteJsonFileToolRequest(
		@NotBlank(message = "relativePath must not be blank")
		@Size(max = 512, message = "relativePath must be at most 512 characters")
		String relativePath,
		@NotNull(message = "jsonData is required")
		Object jsonData,
		Boolean overwrite,
		Boolean prettyPrint) {
}
