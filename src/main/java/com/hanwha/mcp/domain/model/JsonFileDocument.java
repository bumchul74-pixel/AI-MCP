package com.hanwha.mcp.domain.model;

public record JsonFileDocument(String relativePath, String json, long sizeBytes) {
}
