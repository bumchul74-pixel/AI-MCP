package com.hanwha.mcp.domain.model;

import java.util.List;
import java.util.Map;

public record AboxCypherExecution(
		String database,
		List<String> columns,
		List<Map<String, Object>> records,
		boolean truncated) {

	public AboxCypherExecution {
		columns = List.copyOf(columns);
		records = List.copyOf(records);
	}
}
