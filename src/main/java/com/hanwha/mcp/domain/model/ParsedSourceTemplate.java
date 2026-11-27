package com.hanwha.mcp.domain.model;

public record ParsedSourceTemplate(
		String id,
		String bundleId,
		String bundleName,
		String path,
		String kind,
		String packageName,
		String symbolsJson,
		String content) {
}
