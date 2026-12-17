package com.hanwha.mcp.application.dto;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record AboxCypherQuery(
		String cypher,
		Map<String, Object> parameters,
		int maxRecords) {

	public AboxCypherQuery {
		cypher = cypher == null ? "" : cypher.trim();
		parameters = parameters == null
			? Map.of()
			: Collections.unmodifiableMap(new LinkedHashMap<>(parameters));
		maxRecords = maxRecords <= 0 ? 100 : maxRecords;
	}
}
