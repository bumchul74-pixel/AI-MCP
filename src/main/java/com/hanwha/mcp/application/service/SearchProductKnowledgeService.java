package com.hanwha.mcp.application.service;

import com.hanwha.mcp.application.dto.ProductKnowledgeAnswer;
import com.hanwha.mcp.application.dto.ProductKnowledgeQuery;
import com.hanwha.mcp.application.usecase.SearchProductKnowledgeUseCase;
import com.hanwha.mcp.domain.repository.ProductKnowledgeRepository;

public class SearchProductKnowledgeService implements SearchProductKnowledgeUseCase {
    private final ProductKnowledgeRepository repository;

    public SearchProductKnowledgeService(ProductKnowledgeRepository repository) {
        this.repository = repository;
    }

    @Override
    public ProductKnowledgeAnswer search(ProductKnowledgeQuery query) {
        if (query == null || query.question() == null || query.question().isBlank()
                || query.question().length() > 4000) {
            throw new IllegalArgumentException("question must contain 1 to 4000 characters");
        }
        int topK = query.topK() == null ? 3 : query.topK();
        if (topK < 1 || topK > 5) throw new IllegalArgumentException("top_k must be between 1 and 5");
        var sources = repository.search(query.question().trim(), topK);
        if (sources.isEmpty()) return new ProductKnowledgeAnswer("관련 제품 문서 근거를 찾지 못했습니다.", sources);
        var answer = new StringBuilder("제품 문서에서 확인한 내용입니다. 실시간 운영 상태는 포함하지 않습니다.");
        for (int index = 0; index < sources.size(); index++) {
            var source = sources.get(index);
            answer.append("\n\n[").append(index + 1).append("] ").append(source.heading())
                .append(" · ").append(source.status()).append("\n")
                .append(source.content()).append("\n출처: ").append(source.source());
        }
        return new ProductKnowledgeAnswer(answer.toString(), sources);
    }
}
