package com.hanwha.mcp.bootstrap.mcp.dto;

import com.hanwha.mcp.domain.model.ParsedSourceTemplate;
import java.util.List;

public record ParsedSourceTemplateToolResponse(
	String id, String bundleId, String bundleName, String path, String kind,
	String packageName, String symbolsJson, String content) {
	public static ParsedSourceTemplateToolResponse from(ParsedSourceTemplate value) {
		return new ParsedSourceTemplateToolResponse(value.id(), value.bundleId(), value.bundleName(),
			value.path(), value.kind(), value.packageName(), value.symbolsJson(), value.content());
	}

	public record SearchResults(int count, List<ParsedSourceTemplateToolResponse> templates) {
		public static SearchResults from(List<ParsedSourceTemplate> values) {
			return new SearchResults(values.size(), values.stream().map(ParsedSourceTemplateToolResponse::from).toList());
		}
	}
}
