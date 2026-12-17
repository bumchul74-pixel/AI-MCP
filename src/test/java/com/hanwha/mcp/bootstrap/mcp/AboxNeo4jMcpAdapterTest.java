package com.hanwha.mcp.bootstrap.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;

import com.hanwha.mcp.application.usecase.ExecuteAboxCypherUseCase;
import com.hanwha.mcp.common.exception.InvalidMcpInputException;
import com.hanwha.mcp.domain.model.AboxCypherExecution;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

class AboxNeo4jMcpAdapterTest {

	@Test
	void returnsJsonCompatibleCypherRecords() {
		var registry = new SimpleMeterRegistry();
		var adapter = adapter(registry);

		var response = adapter.executeAboxCypher(
			"MATCH (n:Document) WHERE n.id = $id RETURN n.id AS id",
			Map.of("id", "D001"),
			20);

		assertThat(response.database()).isEqualTo("abox");
		assertThat(response.columns()).containsExactly("id");
		assertThat(response.records()).containsExactly(Map.of("id", "D001"));
		assertThat(response.count()).isEqualTo(1);
		assertThat(response.truncated()).isFalse();
		assertThat(registry.counter("mcp.tool.invocation.count", "tool", "execute_abox_cypher").count())
			.isEqualTo(1.0);
	}

	@Test
	void rejectsBlankCypher() {
		var adapter = adapter(new SimpleMeterRegistry());

		assertThatThrownBy(() -> adapter.executeAboxCypher(" ", null, null))
			.isInstanceOf(InvalidMcpInputException.class)
			.hasMessageContaining("cypher");
	}

	private AboxNeo4jMcpAdapter adapter(SimpleMeterRegistry registry) {
		ExecuteAboxCypherUseCase useCase = query -> new AboxCypherExecution(
			"abox", List.of("id"), List.of(Map.of("id", query.parameters().get("id"))), false);
		return new AboxNeo4jMcpAdapter(
			useCase,
			Validation.buildDefaultValidatorFactory().getValidator(),
			registry);
	}
}
