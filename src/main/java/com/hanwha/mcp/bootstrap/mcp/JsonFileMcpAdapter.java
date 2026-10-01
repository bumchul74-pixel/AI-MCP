package com.hanwha.mcp.bootstrap.mcp;

import java.util.Set;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import com.hanwha.mcp.application.dto.WriteJsonFileCommand;
import com.hanwha.mcp.application.usecase.ReadJsonFileUseCase;
import com.hanwha.mcp.application.usecase.WriteJsonFileUseCase;
import com.hanwha.mcp.bootstrap.mcp.dto.ReadJsonFileToolRequest;
import com.hanwha.mcp.bootstrap.mcp.dto.ReadJsonFileToolResponse;
import com.hanwha.mcp.bootstrap.mcp.dto.WriteJsonFileToolRequest;
import com.hanwha.mcp.bootstrap.mcp.dto.WriteJsonFileToolResponse;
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
public class JsonFileMcpAdapter {

	private static final Logger log = LoggerFactory.getLogger(JsonFileMcpAdapter.class);
	private static final String WRITE_TOOL = "write_json_file";
	private static final String READ_TOOL = "read_json_file";

	private final WriteJsonFileUseCase writeUseCase;
	private final ReadJsonFileUseCase readUseCase;
	private final ObjectMapper objectMapper;
	private final Validator validator;
	private final MeterRegistry meterRegistry;

	public JsonFileMcpAdapter(
			WriteJsonFileUseCase writeUseCase,
			ReadJsonFileUseCase readUseCase,
			ObjectMapper objectMapper,
			Validator validator,
			MeterRegistry meterRegistry) {
		this.writeUseCase = writeUseCase;
		this.readUseCase = readUseCase;
		this.objectMapper = objectMapper;
		this.validator = validator;
		this.meterRegistry = meterRegistry;
	}

	@McpTool(name = WRITE_TOOL, title = "Write JSON File",
		description = "Writes JSON data to a UTF-8 .json file below the configured JSON root directory.",
		annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = true,
			idempotentHint = false, openWorldHint = false),
		generateOutputSchema = true)
	public WriteJsonFileToolResponse writeJsonFile(
			@McpToolParam(required = true, description = "Relative .json file path below the configured root.")
			String relativePath,
			@McpToolParam(required = true, description = "Any non-null JSON object, array, string, number, or boolean.")
			Object jsonData,
			@McpToolParam(required = false, description = "Replace an existing file; defaults to false.")
			Boolean overwrite,
			@McpToolParam(required = false, description = "Pretty-print JSON; defaults to true.")
			Boolean prettyPrint) {
		var sample = Timer.start(this.meterRegistry);
		try {
			var request = validate(new WriteJsonFileToolRequest(relativePath, jsonData, overwrite, prettyPrint));
			String json = this.objectMapper.writeValueAsString(request.jsonData());
			var result = this.writeUseCase.write(new WriteJsonFileCommand(
				request.relativePath(), json, request.overwrite(), request.prettyPrint()));
			recordSuccess(WRITE_TOOL);
			return WriteJsonFileToolResponse.from(result);
		}
		catch (JacksonException exception) {
			recordFailure(WRITE_TOOL, "invalid-json");
			throw new InvalidMcpInputException("jsonData could not be converted to JSON");
		}
		catch (InvalidMcpInputException exception) {
			recordFailure(WRITE_TOOL, "invalid-input");
			throw exception;
		}
		catch (IllegalArgumentException exception) {
			recordFailure(WRITE_TOOL, "invalid-input");
			throw new InvalidMcpInputException(exception.getMessage());
		}
		catch (RuntimeException exception) {
			recordFailure(WRITE_TOOL, "write-failed");
			throw exception;
		}
		finally {
			stop(sample, WRITE_TOOL);
		}
	}

	@McpTool(name = READ_TOOL, title = "Read JSON File",
		description = "Reads a UTF-8 .json file below the configured JSON root and returns parsed JSON data.",
		annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false,
			idempotentHint = true, openWorldHint = false),
		generateOutputSchema = true)
	public ReadJsonFileToolResponse readJsonFile(
			@McpToolParam(required = true, description = "Relative .json file path below the configured root.")
			String relativePath) {
		var sample = Timer.start(this.meterRegistry);
		try {
			var request = validate(new ReadJsonFileToolRequest(relativePath));
			var document = this.readUseCase.read(request.relativePath());
			Object jsonData = this.objectMapper.readValue(document.json(), Object.class);
			recordSuccess(READ_TOOL);
			return new ReadJsonFileToolResponse(document.relativePath(), jsonData, document.sizeBytes());
		}
		catch (JacksonException exception) {
			recordFailure(READ_TOOL, "invalid-json-file");
			throw new IllegalStateException("Stored JSON data could not be returned", exception);
		}
		catch (InvalidMcpInputException exception) {
			recordFailure(READ_TOOL, "invalid-input");
			throw exception;
		}
		catch (IllegalArgumentException exception) {
			recordFailure(READ_TOOL, "invalid-input");
			throw new InvalidMcpInputException(exception.getMessage());
		}
		catch (RuntimeException exception) {
			recordFailure(READ_TOOL, "read-failed");
			throw exception;
		}
		finally {
			stop(sample, READ_TOOL);
		}
	}

	private <T> T validate(T request) {
		Set<ConstraintViolation<T>> violations = this.validator.validate(request);
		if (!violations.isEmpty()) {
			throw InvalidMcpInputException.from(violations);
		}
		return request;
	}

	private void recordSuccess(String tool) {
		this.meterRegistry.counter("mcp.tool.invocation.count", "tool", tool).increment();
		log.info("mcp_tool_invoked tool={}", tool);
	}

	private void recordFailure(String tool, String reason) {
		this.meterRegistry.counter("mcp.tool.failure.count", "tool", tool).increment();
		log.warn("mcp_tool_failed tool={} reason={}", tool, reason);
	}

	private void stop(Timer.Sample sample, String tool) {
		sample.stop(Timer.builder("mcp.tool.latency").tag("tool", tool).register(this.meterRegistry));
	}
}
