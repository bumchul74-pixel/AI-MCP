package com.hanwha.mcp.bootstrap.mcp.dto;

import com.hanwha.mcp.application.dto.ProductKnowledgeAnswer;
import com.hanwha.mcp.domain.model.ProductKnowledgeExcerpt;
import java.util.List;

public record ProductKnowledgeToolResponse(String answer, List<ProductKnowledgeExcerpt> sources) {
    public static ProductKnowledgeToolResponse from(ProductKnowledgeAnswer result) {
        return new ProductKnowledgeToolResponse(result.answer(), result.sources());
    }
}
