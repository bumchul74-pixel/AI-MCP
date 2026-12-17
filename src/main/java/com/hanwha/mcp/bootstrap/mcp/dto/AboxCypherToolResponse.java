package com.hanwha.mcp.bootstrap.mcp.dto;

import java.util.List;
import java.util.Map;

import com.hanwha.mcp.domain.model.AboxCypherExecution;

public record AboxCypherToolResponse(
		String database,
		List<String> columns,
		int count,
		boolean truncated,
		List<Map<String, Object>> records) {

	public static AboxCypherToolResponse from(AboxCypherExecution execution) {
		return new AboxCypherToolResponse(
			execution.database(),
			execution.columns(),
			execution.records().size(),
			execution.truncated(),
			execution.records());
	}
}
