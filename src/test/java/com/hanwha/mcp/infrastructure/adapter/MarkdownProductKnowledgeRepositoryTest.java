package com.hanwha.mcp.infrastructure.adapter;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MarkdownProductKnowledgeRepositoryTest {
    @TempDir Path directory;

    @Test void indexesHeadingsAndRowsThenRefreshesWhenMarkdownChanges() throws Exception {
        Path file = directory.resolve("guide.md");
        Files.writeString(file, """
            # 제품 안내
            ## 1. 주요 기능 — 현재 구현
            | 화면 | 설명 |
            | --- | --- |
            | 워크플로 관리 | 워크플로 등록과 실행 실패 확인을 지원한다. |
            ## 2. 후속 계획
            | 기능 | 상태 | 설명 |
            | --- | --- | --- |
            | 문서 LLM 전달 | 후속 제안 | LLM으로 근거를 보내 답변을 만든다. |
            """);
        var repository = new MarkdownProductKnowledgeRepository(file);

        assertThat(repository.search("워크플로 등록 실패", 3))
            .anySatisfy(hit -> {
                assertThat(hit.heading()).contains("워크플로 관리");
                assertThat(hit.status()).isEqualTo("현재 구현");
                assertThat(hit.source()).isEqualTo("guide.md");
            });
        assertThat(repository.search("문서 LLM 전달", 3))
            .anySatisfy(hit -> assertThat(hit.status()).isEqualTo("후속 제안"));

        Files.writeString(file, Files.readString(file) + "\n### 새로운 승인 절차\n사용자 승인 후 다음 TASK 실행.\n");
        assertThat(repository.search("사용자 승인 절차", 3))
            .anySatisfy(hit -> assertThat(hit.heading()).contains("새로운 승인 절차"));
    }

    @Test void missingDocumentFailsWithoutLeakingPath() {
        Path file = directory.resolve("secret-guide.md");
        var repository = new MarkdownProductKnowledgeRepository(file);
        assertThatThrownBy(() -> repository.search("워크플로", 3))
            .isInstanceOf(IllegalStateException.class).hasMessageNotContaining(file.toString());
    }
}
