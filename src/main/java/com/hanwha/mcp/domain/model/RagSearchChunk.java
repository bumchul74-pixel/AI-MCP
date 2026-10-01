package com.hanwha.mcp.domain.model;

import java.util.List;
import java.util.Map;

public record RagSearchChunk(
		String chunkId,
		String sourceKey,
		String content,
		List<String> entityIds,
		double score,
		String filePath,
		Map<String, Object> metadata) {
}
