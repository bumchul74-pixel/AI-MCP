package com.hanwha.mcp.application.dto;

public record WriteJsonFileCommand(
		String relativePath,
		String json,
		Boolean overwrite,
		Boolean prettyPrint) {
}
