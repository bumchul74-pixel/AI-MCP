package com.hanwha.mcp.bootstrap.mcp;

import com.hanwha.mcp.application.dto.RagSearchQuery;
import com.hanwha.mcp.application.usecase.SearchRagUseCase;
import com.hanwha.mcp.bootstrap.mcp.dto.RagSearchToolRequest;
import com.hanwha.mcp.bootstrap.mcp.dto.RagSearchToolResponse;
import com.hanwha.mcp.common.exception.InvalidMcpInputException;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

@Component
public class RagSearchMcpAdapter {
	private static final Logger log = LoggerFactory.getLogger(RagSearchMcpAdapter.class);
	private static final String TOOL_NAME = "rag_search";
	private final SearchRagUseCase useCase;
	private final Validator validator;
	private final MeterRegistry meterRegistry;

	public RagSearchMcpAdapter(SearchRagUseCase useCase, Validator validator, MeterRegistry meterRegistry) {
		this.useCase = useCase;
		this.validator = validator;
		this.meterRegistry = meterRegistry;
	}

	@McpTool(name = TOOL_NAME, title = "RAG Search",
		description = "Searches the configured RAG knowledge store and returns normalized documents and source chunks.",
		annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false,
			idempotentHint = true, openWorldHint = false),
		generateOutputSchema = true)
	public RagSearchToolResponse search(
			@McpToolParam(required = true, description = "Search query, limited to 4000 characters.") String query,
			@McpToolParam(required = false, description = "Maximum result count from 1 to 20; defaults to 5.") Integer top_k,
			@McpToolParam(required = false, description = "Optional exact project scope.") String projectId) {
		var sample = Timer.start(this.meterRegistry);
		try {
			var request = validate(new RagSearchToolRequest(query, top_k, projectId));
			var result = this.useCase.search(new RagSearchQuery(request.query(), request.topK(), request.projectId()));
			this.meterRegistry.counter("mcp.tool.invocation.count", "tool", TOOL_NAME).increment();
			log.info("mcp_tool_invoked tool={} result_count={}", TOOL_NAME, result.chunks().size());
			return RagSearchToolResponse.from(result);
		}
		catch (RuntimeException exception) {
			this.meterRegistry.counter("mcp.tool.failure.count", "tool", TOOL_NAME).increment();
			log.warn("mcp_tool_failed tool={} reason={}", TOOL_NAME, safeReason(exception));
			throw exception;
		}
		finally {
			sample.stop(Timer.builder("mcp.tool.latency").tag("tool", TOOL_NAME).register(this.meterRegistry));
		}
	}

	private RagSearchToolRequest validate(RagSearchToolRequest request) {
		Set<ConstraintViolation<RagSearchToolRequest>> violations = this.validator.validate(request);
		if (!violations.isEmpty()) throw InvalidMcpInputException.from(violations);
		return request;
	}

	private String safeReason(RuntimeException exception) {
		if (exception instanceof InvalidMcpInputException) return "invalid-input";
		return "rag-search-failed";
	}
}
