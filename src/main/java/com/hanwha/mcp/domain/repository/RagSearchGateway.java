package com.hanwha.mcp.domain.repository;

import com.hanwha.mcp.domain.model.RagSearchResult;

public interface RagSearchGateway {
	RagSearchResult search(String query, int topK, String projectId);
}
