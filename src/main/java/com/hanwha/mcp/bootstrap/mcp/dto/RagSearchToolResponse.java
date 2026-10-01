package com.hanwha.mcp.bootstrap.mcp.dto;

import com.hanwha.mcp.domain.model.RagSearchChunk;
import com.hanwha.mcp.domain.model.RagSearchResult;
import java.util.List;

public record RagSearchToolResponse(List<String> documents, List<RagSearchChunk> chunks) {
	public static RagSearchToolResponse from(RagSearchResult result) {
		return new RagSearchToolResponse(result.documents(), result.chunks());
	}
}
