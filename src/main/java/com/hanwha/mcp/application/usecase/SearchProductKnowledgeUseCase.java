package com.hanwha.mcp.application.usecase;

import com.hanwha.mcp.application.dto.ProductKnowledgeAnswer;
import com.hanwha.mcp.application.dto.ProductKnowledgeQuery;

public interface SearchProductKnowledgeUseCase {
    ProductKnowledgeAnswer search(ProductKnowledgeQuery query);
}
