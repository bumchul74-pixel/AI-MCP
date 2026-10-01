package com.hanwha.mcp.bootstrap.mcp.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RagSearchToolRequest(
		@NotBlank(message = "query is required")
		@Size(max = 4000, message = "query must not exceed 4000 characters")
		String query,
		@Min(value = 1, message = "top_k must be at least 1")
		@Max(value = 20, message = "top_k must not exceed 20")
		Integer topK,
		@Size(max = 200, message = "projectId must not exceed 200 characters")
		String projectId) {
}
