package com.hanwha.mcp.application.service;

import com.hanwha.mcp.application.dto.ProductKnowledgeQuery;
import com.hanwha.mcp.domain.model.ProductKnowledgeExcerpt;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SearchProductKnowledgeServiceTest {
    @Test void returnsCitedAnswerWithoutGeneratingModelText() {
        var source = new ProductKnowledgeExcerpt("워크플로 실행", "현재 구현", "저장 버전으로 실행한다.", "guide.md");
        var service = new SearchProductKnowledgeService((question, limit) -> List.of(source));
        var answer = service.search(new ProductKnowledgeQuery("워크플로 실행 방법", null));

        assertThat(answer.answer()).contains("저장 버전으로 실행한다.", "현재 구현", "출처: guide.md");
        assertThat(answer.sources()).containsExactly(source);
    }

    @Test void validatesQueryAndReportsNoEvidence() {
        var service = new SearchProductKnowledgeService((question, limit) -> List.of());
        assertThatThrownBy(() -> service.search(new ProductKnowledgeQuery(" ", 3)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.search(new ProductKnowledgeQuery("워크플로", 6)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThat(service.search(new ProductKnowledgeQuery("없는 주제", 3)).answer())
            .contains("근거를 찾지 못했습니다");
    }
}
