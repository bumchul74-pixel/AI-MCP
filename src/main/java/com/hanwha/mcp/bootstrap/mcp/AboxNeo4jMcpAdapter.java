package com.hanwha.mcp.bootstrap.mcp;

import java.util.Map;
import java.util.Set;

import com.hanwha.mcp.application.usecase.ExecuteAboxCypherUseCase;
import com.hanwha.mcp.bootstrap.mcp.dto.AboxCypherToolRequest;
import com.hanwha.mcp.bootstrap.mcp.dto.AboxCypherToolResponse;
import com.hanwha.mcp.common.exception.InvalidMcpInputException;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

@Component
public class AboxNeo4jMcpAdapter {

	private static final Logger log = LoggerFactory.getLogger(AboxNeo4jMcpAdapter.class);
	private static final String TOOL_NAME = "execute_abox_cypher";

	private final ExecuteAboxCypherUseCase useCase;
	private final Validator validator;
	private final MeterRegistry meterRegistry;

	public AboxNeo4jMcpAdapter(
			ExecuteAboxCypherUseCase useCase,
			Validator validator,
			MeterRegistry meterRegistry) {
		this.useCase = useCase;
		this.validator = validator;
		this.meterRegistry = meterRegistry;
	}

	@McpTool(
		name = TOOL_NAME,
		title = "Execute A-BOX Neo4j Cypher",
		description = "Executes one read-only parameterized Cypher statement against A-BOX Neo4j and returns JSON-compatible records. Mutating clauses and procedure calls are blocked.",
		generateOutputSchema = true)
	public AboxCypherToolResponse executeAboxCypher(
			@McpToolParam(description = "Read-only Cypher statement. Use $name placeholders for parameters.")
			String cypher,
			@McpToolParam(required = false, description = "Optional Cypher parameters as a JSON object, for example {\"projectId\":\"A001\"}.")
			Map<String, Object> parameters,
			@McpToolParam(required = false, description = "Maximum records from 1 to 1000. Defaults to 100.")
			Integer maxRecords) {
		var sample = Timer.start(this.meterRegistry);
		try {
			var request = validate(new AboxCypherToolRequest(cypher, parameters, maxRecords));
			var response = AboxCypherToolResponse.from(this.useCase.execute(request.toQuery()));
			this.meterRegistry.counter("mcp.tool.invocation.count", "tool", TOOL_NAME).increment();
			log.info("mcp_tool_invoked tool={} resultCount={} truncated={}",
				TOOL_NAME, response.count(), response.truncated());
			return response;
		}
		catch (IllegalArgumentException exception) {
			this.meterRegistry.counter("mcp.tool.failure.count", "tool", TOOL_NAME).increment();
			log.warn("mcp_tool_failed tool={} reason={}", TOOL_NAME, sanitize(exception.getMessage()));
			throw new InvalidMcpInputException(exception.getMessage());
		}
		catch (RuntimeException exception) {
			this.meterRegistry.counter("mcp.tool.failure.count", "tool", TOOL_NAME).increment();
			log.warn("mcp_tool_failed tool={} reason={}", TOOL_NAME, sanitize(exception.getMessage()));
			throw exception;
		}
		finally {
			sample.stop(Timer.builder("mcp.tool.latency").tag("tool", TOOL_NAME).register(this.meterRegistry));
		}
	}

	private <T> T validate(T request) {
		Set<ConstraintViolation<T>> violations = this.validator.validate(request);
		if (!violations.isEmpty()) {
			throw InvalidMcpInputException.from(violations);
		}
		return request;
	}

	private static String sanitize(String message) {
		return message == null || message.isBlank() ? "unknown" : message.replaceAll("[\\r\\n\\t]", " ");
	}
}
