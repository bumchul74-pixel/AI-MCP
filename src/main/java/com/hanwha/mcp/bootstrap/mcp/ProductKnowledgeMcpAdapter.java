package com.hanwha.mcp.bootstrap.mcp;

import com.hanwha.mcp.application.dto.ProductKnowledgeQuery;
import com.hanwha.mcp.application.usecase.SearchProductKnowledgeUseCase;
import com.hanwha.mcp.bootstrap.mcp.dto.ProductKnowledgeToolRequest;
import com.hanwha.mcp.bootstrap.mcp.dto.ProductKnowledgeToolResponse;
import com.hanwha.mcp.common.exception.InvalidMcpInputException;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

@Component
public class ProductKnowledgeMcpAdapter {
    private static final String TOOL_NAME = "search_product_knowledge";
    private static final Logger log = LoggerFactory.getLogger(ProductKnowledgeMcpAdapter.class);
    private final SearchProductKnowledgeUseCase useCase;
    private final Validator validator;
    private final MeterRegistry metrics;

    public ProductKnowledgeMcpAdapter(SearchProductKnowledgeUseCase useCase, Validator validator,
            MeterRegistry metrics) {
        this.useCase = useCase;
        this.validator = validator;
        this.metrics = metrics;
    }

    @McpTool(name = TOOL_NAME, title = "Search Product Knowledge",
        description = "Answers AI-WORKFLOW feature and process questions from a configured Markdown guide, with source and implementation status. No LLM call.",
        annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false,
            idempotentHint = true, openWorldHint = false), generateOutputSchema = true)
    public ProductKnowledgeToolResponse search(
            @McpToolParam(required = true, description = "Product feature or process question, up to 4000 characters.") String question,
            @McpToolParam(required = false, description = "Maximum matching sections, from 1 to 5; defaults to 3.") Integer top_k) {
        var sample = Timer.start(metrics);
        try {
            var request = new ProductKnowledgeToolRequest(question, top_k);
            var violations = validator.validate(request);
            if (!violations.isEmpty()) throw InvalidMcpInputException.from(violations);
            var result = useCase.search(new ProductKnowledgeQuery(request.question(), request.topK()));
            metrics.counter("mcp.tool.invocation.count", "tool", TOOL_NAME).increment();
            log.info("mcp_tool_invoked tool={} result_count={}", TOOL_NAME, result.sources().size());
            return ProductKnowledgeToolResponse.from(result);
        } catch (RuntimeException exception) {
            metrics.counter("mcp.tool.failure.count", "tool", TOOL_NAME).increment();
            log.warn("mcp_tool_failed tool={} reason={}", TOOL_NAME,
                exception instanceof InvalidMcpInputException ? "invalid-input" : "knowledge-search-failed");
            throw exception;
        } finally {
            sample.stop(Timer.builder("mcp.tool.latency").tag("tool", TOOL_NAME).register(metrics));
        }
    }
}
