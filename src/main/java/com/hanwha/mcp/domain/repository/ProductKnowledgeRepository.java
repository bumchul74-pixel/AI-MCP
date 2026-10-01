package com.hanwha.mcp.domain.repository;

import com.hanwha.mcp.domain.model.ProductKnowledgeExcerpt;
import java.util.List;

public interface ProductKnowledgeRepository {
    List<ProductKnowledgeExcerpt> search(String question, int limit);
}
