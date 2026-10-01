package com.hanwha.mcp.domain.model;

import java.util.List;

public record RagSearchResult(List<String> documents, List<RagSearchChunk> chunks) {
}
