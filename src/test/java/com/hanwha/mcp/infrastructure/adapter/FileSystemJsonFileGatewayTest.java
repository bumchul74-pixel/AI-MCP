package com.hanwha.mcp.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileSystemJsonFileGatewayTest {

	@TempDir
	Path root;

	@Test
	void writesAndReadsJsonBelowConfiguredRoot() throws IOException {
		var gateway = gateway(1_024);

		var writeResult = gateway.write("nested/sample.json", "{\"name\":\"Hanwha\",\"active\":true}", false, true);
		var document = gateway.read("nested/sample.json");

		assertThat(writeResult.overwritten()).isFalse();
		assertThat(Files.readString(this.root.resolve("nested/sample.json"))).contains("\n");
		assertThat(document.json()).isEqualTo("{\"name\":\"Hanwha\",\"active\":true}");
		assertThat(document.sizeBytes()).isEqualTo(writeResult.sizeBytes());
	}

	@Test
	void rejectsPathTraversal() {
		var gateway = gateway(1_024);

		assertThatThrownBy(() -> gateway.write("../outside.json", "{}", false, true))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("must stay within");
	}

	@Test
	void requiresExplicitOverwrite() {
		var gateway = gateway(1_024);
		gateway.write("sample.json", "{\"version\":1}", false, false);

		assertThatThrownBy(() -> gateway.write("sample.json", "{\"version\":2}", false, false))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("overwrite");
		assertThat(gateway.write("sample.json", "{\"version\":2}", true, false).overwritten()).isTrue();
	}

	@Test
	void rejectsFilesAboveConfiguredLimit() {
		var gateway = gateway(5);

		assertThatThrownBy(() -> gateway.write("large.json", "{\"value\":123}", false, false))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("maximum file size");
	}

	@Test
	void rejectsInvalidJsonWhenReading() throws IOException {
		Files.writeString(this.root.resolve("invalid.json"), "not-json");

		assertThatThrownBy(() -> gateway(1_024).read("invalid.json"))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("File does not contain valid JSON");
	}

	private FileSystemJsonFileGateway gateway(long maxBytes) {
		return new FileSystemJsonFileGateway(this.root.toString(), maxBytes, new ObjectMapper());
	}
}
