package com.hanwha.mcp.bootstrap.mcp;

import com.hanwha.mcp.application.dto.ProductKnowledgeAnswer;
import com.hanwha.mcp.common.exception.InvalidMcpInputException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.validation.Validation;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.annotation.McpTool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductKnowledgeMcpAdapterTest {
    @Test void exposesReadOnlyToolWithStructuredAnswerAndMetrics() throws Exception {
        var metrics = new SimpleMeterRegistry();
        var adapter = new ProductKnowledgeMcpAdapter(
            query -> new ProductKnowledgeAnswer("근거가 있는 답변", List.of()),
            Validation.buildDefaultValidatorFactory().getValidator(), metrics);

        assertThat(adapter.search("워크플로란?", 2).answer()).isEqualTo("근거가 있는 답변");
        assertThat(metrics.counter("mcp.tool.invocation.count", "tool", "search_product_knowledge").count()).isEqualTo(1);
        McpTool annotation = ProductKnowledgeMcpAdapter.class
            .getMethod("search", String.class, Integer.class).getAnnotation(McpTool.class);
        assertThat(annotation.name()).isEqualTo("search_product_knowledge");
        assertThat(annotation.annotations().readOnlyHint()).isTrue();
    }

    @Test void rejectsBlankQuestionAndOversizedTopK() {
        var adapter = new ProductKnowledgeMcpAdapter(
            query -> new ProductKnowledgeAnswer("답변", List.of()),
            Validation.buildDefaultValidatorFactory().getValidator(), new SimpleMeterRegistry());
        assertThatThrownBy(() -> adapter.search(" ", 2)).isInstanceOf(InvalidMcpInputException.class);
        assertThatThrownBy(() -> adapter.search("워크플로", 6)).isInstanceOf(InvalidMcpInputException.class);
    }
}
