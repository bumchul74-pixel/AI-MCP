package com.hanwha.mcp.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hanwha.mcp.application.dto.RagSearchQuery;
import com.hanwha.mcp.domain.model.RagSearchResult;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class SearchRagServiceTest {
	@Test
	void appliesDefaultTopK() {
		var capturedTopK = new AtomicInteger();
		var service = new SearchRagService((query, topK, projectId) -> {
			capturedTopK.set(topK);
			return new RagSearchResult(List.of(), List.of());
		});

		var result = service.search(new RagSearchQuery(" TestController ", null, " management "));

		assertThat(capturedTopK).hasValue(5);
		assertThat(result.documents()).isEmpty();
	}

	@Test
	void rejectsBlankQueryBeforeCallingGateway() {
		var service = new SearchRagService((query, topK, projectId) -> {
			throw new AssertionError("gateway must not be called");
		});

		assertThatThrownBy(() -> service.search(new RagSearchQuery(" ", 5, "management")))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessage("query is required");
	}
}
