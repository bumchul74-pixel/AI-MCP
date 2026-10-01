package com.hanwha.mcp.bootstrap.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hanwha.mcp.common.exception.InvalidMcpInputException;
import com.hanwha.mcp.domain.model.RagSearchChunk;
import com.hanwha.mcp.domain.model.RagSearchResult;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.validation.Validation;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RagSearchMcpAdapterTest {
	@Test
	void exposesStructuredRagResultAndMetrics() {
		var registry = new SimpleMeterRegistry();
		var adapter = new RagSearchMcpAdapter(
			query -> new RagSearchResult(List.of("document"), List.of(new RagSearchChunk(
				"c1", "s1", "content", List.of(), 1.0, "TestController.java", Map.of()))),
			Validation.buildDefaultValidatorFactory().getValidator(), registry);

		var response = adapter.search("TestController", 5, "management");

		assertThat(response.documents()).containsExactly("document");
		assertThat(response.chunks()).extracting(RagSearchChunk::chunkId).containsExactly("c1");
		assertThat(registry.counter("mcp.tool.invocation.count", "tool", "rag_search").count()).isEqualTo(1.0);
	}

	@Test
	void rejectsBlankQueryWithoutExposingItsValue() {
		var registry = new SimpleMeterRegistry();
		var adapter = new RagSearchMcpAdapter(
			query -> new RagSearchResult(List.of(), List.of()),
			Validation.buildDefaultValidatorFactory().getValidator(), registry);

		assertThatThrownBy(() -> adapter.search(" ", 5, null))
			.isInstanceOf(InvalidMcpInputException.class)
			.hasMessageContaining("query is required");
		assertThat(registry.counter("mcp.tool.failure.count", "tool", "rag_search").count()).isEqualTo(1.0);
	}
}
