package com.hanwha.mcp.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;

import com.hanwha.mcp.application.dto.AboxCypherQuery;
import com.hanwha.mcp.domain.model.AboxCypherExecution;
import com.hanwha.mcp.domain.repository.AboxCypherRepository;
import org.junit.jupiter.api.Test;

class ExecuteAboxCypherServiceTest {

	@Test
	void executesParameterizedReadOnlyCypher() {
		var repository = new CapturingRepository();
		var service = new ExecuteAboxCypherService(repository);
		var query = new AboxCypherQuery(
			"MATCH (n:Document) WHERE n.projectId = $projectId RETURN n.name",
			Map.of("projectId", "A001"),
			25);

		var result = service.execute(query);

		assertThat(repository.cypher).isEqualTo(query.cypher());
		assertThat(repository.parameters).containsEntry("projectId", "A001");
		assertThat(repository.maxRecords).isEqualTo(25);
		assertThat(result.records()).containsExactly(Map.of("n.name", "Guide"));
	}

	@Test
	void permitsBlockedWordsInsideLiteralsIdentifiersAndComments() {
		var service = new ExecuteAboxCypherService(new CapturingRepository());

		service.execute(new AboxCypherQuery(
			"MATCH (n) WHERE n.message = 'DELETE SET CALL' RETURN n.`create` // MERGE\nLIMIT 1",
			Map.of(),
			10));
	}

	@Test
	void rejectsMutatingClausesAndProcedureCalls() {
		var service = new ExecuteAboxCypherService(new CapturingRepository());

		assertThatThrownBy(() -> service.execute(new AboxCypherQuery(
			"MATCH (n) SET n.active = true RETURN n", Map.of(), 10)))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("read-only Cypher");

		assertThatThrownBy(() -> service.execute(new AboxCypherQuery(
			"CALL db.labels()", Map.of(), 10)))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("CALL");
	}

	@Test
	void rejectsMultipleStatementsAndExcessiveRecordLimit() {
		var service = new ExecuteAboxCypherService(new CapturingRepository());

		assertThatThrownBy(() -> service.execute(new AboxCypherQuery(
			"MATCH (n) RETURN n; MATCH (m) RETURN m", Map.of(), 10)))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("one Cypher statement");

		assertThatThrownBy(() -> service.execute(new AboxCypherQuery(
			"MATCH (n) RETURN n", Map.of(), 1_001)))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("maxRecords must be at most 1000");
	}

	private static final class CapturingRepository implements AboxCypherRepository {
		private String cypher;
		private Map<String, Object> parameters;
		private int maxRecords;

		@Override
		public AboxCypherExecution executeRead(
				String cypher, Map<String, Object> parameters, int maxRecords) {
			this.cypher = cypher;
			this.parameters = parameters;
			this.maxRecords = maxRecords;
			return new AboxCypherExecution(
				"abox", List.of("n.name"), List.of(Map.of("n.name", "Guide")), false);
		}
	}
}
