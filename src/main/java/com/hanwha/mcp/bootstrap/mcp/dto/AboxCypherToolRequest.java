package com.hanwha.mcp.bootstrap.mcp.dto;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.hanwha.mcp.application.dto.AboxCypherQuery;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AboxCypherToolRequest(
		@NotBlank @Size(max = 20_000) String cypher,
		Map<String, Object> parameters,
		@Min(1) @Max(1_000) Integer maxRecords) {

	public AboxCypherToolRequest {
		cypher = cypher == null ? null : cypher.trim();
		parameters = parameters == null
			? Map.of()
			: Collections.unmodifiableMap(new LinkedHashMap<>(parameters));
		maxRecords = maxRecords == null ? 100 : maxRecords;
	}

	public AboxCypherQuery toQuery() {
		return new AboxCypherQuery(this.cypher, this.parameters, this.maxRecords);
	}
}
