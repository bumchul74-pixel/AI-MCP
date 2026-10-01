package com.hanwha.mcp.domain.model;

public record JsonFileWriteResult(String relativePath, long sizeBytes, boolean overwritten) {
}
