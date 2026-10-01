package com.hanwha.mcp.bootstrap.mcp.dto;

import com.hanwha.mcp.domain.model.JsonFileWriteResult;

public record WriteJsonFileToolResponse(String relativePath, long sizeBytes, boolean overwritten) {

	public static WriteJsonFileToolResponse from(JsonFileWriteResult result) {
		return new WriteJsonFileToolResponse(result.relativePath(), result.sizeBytes(), result.overwritten());
	}
}
