package com.hanwha.mcp.bootstrap.mcp.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProductKnowledgeToolRequest(
    @NotBlank(message = "question is required")
    @Size(max = 4000, message = "question must not exceed 4000 characters") String question,
    @Min(value = 1, message = "top_k must be at least 1")
    @Max(value = 5, message = "top_k must not exceed 5") Integer topK) { }
