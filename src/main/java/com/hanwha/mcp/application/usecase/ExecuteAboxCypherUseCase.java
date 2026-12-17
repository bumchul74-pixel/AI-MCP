package com.hanwha.mcp.application.usecase;

import com.hanwha.mcp.application.dto.AboxCypherQuery;
import com.hanwha.mcp.domain.model.AboxCypherExecution;

public interface ExecuteAboxCypherUseCase {

	AboxCypherExecution execute(AboxCypherQuery query);
}
