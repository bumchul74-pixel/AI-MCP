package com.hanwha.mcp.bootstrap.mcp;

import com.hanwha.mcp.application.dto.LlmGenerationQuery;
import com.hanwha.mcp.application.usecase.GenerateLlmResponseUseCase;
import com.hanwha.mcp.bootstrap.mcp.dto.LlmGenerationToolRequest;
import com.hanwha.mcp.bootstrap.mcp.dto.LlmGenerationToolResponse;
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
import org.springframework.ai.mcp.annotation.context.McpSyncRequestContext;
import org.springframework.stereotype.Component;

@Component
public class LlmGenerationMcpAdapter {
	private static final Logger log = LoggerFactory.getLogger(LlmGenerationMcpAdapter.class);
	private static final String TOOL_NAME = "generate_llm_response";

	private final GenerateLlmResponseUseCase useCase;
	private final Validator validator;
	private final MeterRegistry meterRegistry;

	public LlmGenerationMcpAdapter(GenerateLlmResponseUseCase useCase, Validator validator,
			MeterRegistry meterRegistry) {
		this.useCase = useCase;
		this.validator = validator;
		this.meterRegistry = meterRegistry;
	}

	@McpTool(name = TOOL_NAME, title = "Generate LLM Response",
		description = "Generates text with the configured OpenAI or Gemini provider using an optional reference context.",
		generateOutputSchema = true)
	public LlmGenerationToolResponse generate(
			@McpToolParam(required = true, description = "Instruction or question for the configured LLM provider.") String prompt,
			@McpToolParam(required = false, description = "Optional trusted reference context used to ground the response.") String context) {
		var sample = Timer.start(this.meterRegistry);
		try {
			var request = validate(new LlmGenerationToolRequest(prompt, context));
			var result = this.useCase.generate(new LlmGenerationQuery(request.prompt(), request.context()));
			this.meterRegistry.counter("mcp.tool.invocation.count", "tool", TOOL_NAME).increment();
			log.info("mcp_tool_invoked tool={} provider={} model={}", TOOL_NAME, result.provider(), result.model());
			return LlmGenerationToolResponse.from(result);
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

	@McpTool(name = "generate_llm_response_stream", title = "Stream LLM Response",
		description = "Streams text deltas as MCP progress notifications and returns the complete structured response.",
		generateOutputSchema = true)
	public LlmGenerationToolResponse generateStreaming(McpSyncRequestContext requestContext,
			@McpToolParam(required = true) String prompt,
			@McpToolParam(required = false) String context) {
		var sample = Timer.start(this.meterRegistry);
		try {
			var request = validate(new LlmGenerationToolRequest(prompt, context));
			var result = this.useCase.generateStreaming(
				new LlmGenerationQuery(request.prompt(), request.context()), delta -> {
					if (requestContext.request().progressToken() != null && !delta.isEmpty())
						requestContext.progress(progress -> progress.progress(0).message(delta));
				});
			this.meterRegistry.counter("mcp.tool.invocation.count", "tool", "generate_llm_response_stream").increment();
			return LlmGenerationToolResponse.from(result);
		}
		catch (RuntimeException exception) {
			this.meterRegistry.counter("mcp.tool.failure.count", "tool", "generate_llm_response_stream").increment();
			log.warn("mcp_tool_failed tool=generate_llm_response_stream reason={}", safeReason(exception));
			throw exception;
		}
		finally {
			sample.stop(Timer.builder("mcp.tool.latency").tag("tool", "generate_llm_response_stream")
				.register(this.meterRegistry));
		}
	}

	private LlmGenerationToolRequest validate(LlmGenerationToolRequest request) {
		Set<ConstraintViolation<LlmGenerationToolRequest>> violations = this.validator.validate(request);
		if (!violations.isEmpty()) throw InvalidMcpInputException.from(violations);
		return request;
	}

	private String safeReason(RuntimeException exception) {
		if (exception instanceof InvalidMcpInputException) return "invalid-input";
		return "llm-generation-failed";
	}
}
