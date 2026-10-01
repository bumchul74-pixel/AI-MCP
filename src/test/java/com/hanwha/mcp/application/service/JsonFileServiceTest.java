package com.hanwha.mcp.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hanwha.mcp.application.dto.WriteJsonFileCommand;
import com.hanwha.mcp.domain.model.JsonFileDocument;
import com.hanwha.mcp.domain.model.JsonFileWriteResult;
import com.hanwha.mcp.domain.repository.JsonFileGateway;
import org.junit.jupiter.api.Test;

class JsonFileServiceTest {

	@Test
	void writeAppliesSafeDefaults() {
		var gateway = new CapturingGateway();
		var service = new JsonFileService(gateway);

		service.write(new WriteJsonFileCommand("sample.json", "{\"value\":1}", null, null));

		assertThat(gateway.relativePath).isEqualTo("sample.json");
		assertThat(gateway.overwrite).isFalse();
		assertThat(gateway.prettyPrint).isTrue();
	}

	@Test
	void rejectsNonJsonExtension() {
		var service = new JsonFileService(new CapturingGateway());

		assertThatThrownBy(() -> service.read("sample.txt"))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("relativePath must end with .json");
	}

	private static final class CapturingGateway implements JsonFileGateway {
		private String relativePath;
		private boolean overwrite;
		private boolean prettyPrint;

		@Override
		public JsonFileWriteResult write(String relativePath, String json, boolean overwrite, boolean prettyPrint) {
			this.relativePath = relativePath;
			this.overwrite = overwrite;
			this.prettyPrint = prettyPrint;
			return new JsonFileWriteResult(relativePath, json.length(), false);
		}

		@Override
		public JsonFileDocument read(String relativePath) {
			return new JsonFileDocument(relativePath, "{}", 2);
		}
	}
}
