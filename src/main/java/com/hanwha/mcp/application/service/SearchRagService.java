package com.hanwha.mcp.application.service;

import com.hanwha.mcp.application.dto.RagSearchQuery;
import com.hanwha.mcp.application.usecase.SearchRagUseCase;
import com.hanwha.mcp.domain.model.RagSearchResult;
import com.hanwha.mcp.domain.repository.RagSearchGateway;

public class SearchRagService implements SearchRagUseCase {
	private static final int DEFAULT_TOP_K = 5;
	private final RagSearchGateway gateway;

	public SearchRagService(RagSearchGateway gateway) {
		this.gateway = gateway;
	}

	@Override
	public RagSearchResult search(RagSearchQuery request) {
		if (request == null || request.query() == null || request.query().isBlank()) {
			throw new IllegalArgumentException("query is required");
		}
		int topK = request.topK() == null ? DEFAULT_TOP_K : request.topK();
		if (topK < 1 || topK > 20) {
			throw new IllegalArgumentException("top_k must be between 1 and 20");
		}
		String projectId = request.projectId() == null ? "" : request.projectId().trim();
		return this.gateway.search(request.query().trim(), topK, projectId);
	}
}
