package com.hanwha.mcp.application.dto;

public record RagSearchQuery(String query, Integer topK, String projectId) {
}
