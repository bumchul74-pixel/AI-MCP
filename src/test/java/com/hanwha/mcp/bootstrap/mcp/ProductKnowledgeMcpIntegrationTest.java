package com.hanwha.mcp.bootstrap.mcp;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "mcp.product-knowledge.document-path=src/test/resources/product-knowledge-fixture.md")
class ProductKnowledgeMcpIntegrationTest {
    @Autowired ProductKnowledgeMcpAdapter tool;

    @Test void returnsAnswerFromConfiguredMarkdownThroughMcpAdapter() {
        var result = tool.search("워크플로 등록부터 실패 확인", 3);
        assertThat(result.answer()).contains("실패를 확인한다", "출처: product-knowledge-fixture.md");
        assertThat(result.sources()).anySatisfy(source ->
            assertThat(source.heading()).contains("워크플로 등록부터 실패 확인"));
    }
}
