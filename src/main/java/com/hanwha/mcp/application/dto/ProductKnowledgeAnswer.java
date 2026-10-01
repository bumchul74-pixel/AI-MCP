package com.hanwha.mcp.application.dto;

import com.hanwha.mcp.domain.model.ProductKnowledgeExcerpt;
import java.util.List;

public record ProductKnowledgeAnswer(String answer, List<ProductKnowledgeExcerpt> sources) { }
