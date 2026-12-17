package com.hanwha.mcp.domain.repository;

import java.util.Map;

import com.hanwha.mcp.domain.model.AboxCypherExecution;

public interface AboxCypherRepository {

	AboxCypherExecution executeRead(String cypher, Map<String, Object> parameters, int maxRecords);
}
