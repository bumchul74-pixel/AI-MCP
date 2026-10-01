package com.hanwha.mcp.bootstrap.mcp.dto;

public record ReadJsonFileToolResponse(String relativePath, Object jsonData, long sizeBytes) {
}
