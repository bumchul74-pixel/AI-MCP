package com.hanwha.mcp.application.usecase;

import com.hanwha.mcp.application.dto.RagSearchQuery;
import com.hanwha.mcp.domain.model.RagSearchResult;

public interface SearchRagUseCase {
	RagSearchResult search(RagSearchQuery query);
}
