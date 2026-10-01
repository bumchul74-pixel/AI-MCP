package com.hanwha.mcp.bootstrap.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import tools.jackson.databind.ObjectMapper;
import com.hanwha.mcp.application.service.JsonFileService;
import com.hanwha.mcp.common.exception.InvalidMcpInputException;
import com.hanwha.mcp.infrastructure.adapter.FileSystemJsonFileGateway;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JsonFileMcpAdapterTest {

	@TempDir
	Path root;

	@Test
	void writesAndReadsArbitraryJsonThroughToolContract() {
		var registry = new SimpleMeterRegistry();
		var adapter = adapter(registry);
		var jsonData = Map.of("name", "Hanwha", "items", List.of(1, 2, 3));

		var written = adapter.writeJsonFile("tool/sample.json", jsonData, null, null);
		var read = adapter.readJsonFile("tool/sample.json");

		assertThat(written.relativePath()).isEqualTo("tool/sample.json");
		assertThat(read.jsonData()).isEqualTo(jsonData);
		assertThat(registry.counter("mcp.tool.invocation.count", "tool", "write_json_file").count()).isEqualTo(1);
		assertThat(registry.counter("mcp.tool.invocation.count", "tool", "read_json_file").count()).isEqualTo(1);
	}

	@Test
	void rejectsBlankPath() {
		assertThatThrownBy(() -> adapter(new SimpleMeterRegistry()).writeJsonFile(" ", Map.of(), null, null))
			.isInstanceOf(InvalidMcpInputException.class)
			.hasMessageContaining("relativePath must not be blank");
	}

	private JsonFileMcpAdapter adapter(SimpleMeterRegistry registry) {
		var objectMapper = new ObjectMapper();
		var gateway = new FileSystemJsonFileGateway(this.root.toString(), 1_024 * 1_024, objectMapper);
		var service = new JsonFileService(gateway);
		return new JsonFileMcpAdapter(
			service,
			service,
			objectMapper,
			Validation.buildDefaultValidatorFactory().getValidator(),
			registry);
	}
}
