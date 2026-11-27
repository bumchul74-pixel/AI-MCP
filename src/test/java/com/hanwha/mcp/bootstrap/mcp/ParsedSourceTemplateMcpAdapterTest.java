package com.hanwha.mcp.bootstrap.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hanwha.mcp.common.exception.InvalidMcpInputException;
import com.hanwha.mcp.application.usecase.LookupParsedSourceTemplatesUseCase;
import com.hanwha.mcp.domain.model.ParsedSourceTemplate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ParsedSourceTemplateMcpAdapterTest {
	private final FakeRepository repository = new FakeRepository();
	private final ParsedSourceTemplateMcpAdapter adapter = new ParsedSourceTemplateMcpAdapter(repository);

	@Test
	void searchSupportsAllKindsAndNormalizesFilters() {
		var results = adapter.search("project-1", "service", "Order", 5);
		assertThat(results.count()).isEqualTo(1);
		assertThat(results.templates().getFirst().content()).isNull();
		assertThat(repository.projectId).isEqualTo("project-1");
		assertThat(repository.kind).isEqualTo("SERVICE");
		assertThat(repository.keyword).isEqualTo("order");
		assertThat(repository.limit).isEqualTo(5);
		adapter.search("project-1", "mapper", null, null);
		assertThat(repository.kind).isEqualTo("MAPPER");
		assertThat(repository.limit).isEqualTo(10);
	}

	@Test
	void getReturnsFullSourceFromSameProject() {
		var result = adapter.get("project-1", "SourceTemplate:bundle:0");
		assertThat(result.content()).isEqualTo("class OrderService {}");
		assertThat(repository.projectId).isEqualTo("project-1");
		assertThat(repository.fileId).isEqualTo("SourceTemplate:bundle:0");
	}

	@Test
	void rejectsMissingScopeAndInvalidFilters() {
		assertThatThrownBy(() -> adapter.search(" ", "ALL", null, null)).isInstanceOf(InvalidMcpInputException.class);
		assertThatThrownBy(() -> adapter.search("project-1", "SQL", null, null)).isInstanceOf(InvalidMcpInputException.class);
		assertThatThrownBy(() -> adapter.search("project-1", null, null, 21)).isInstanceOf(InvalidMcpInputException.class);
		assertThatThrownBy(() -> adapter.get("project-1", " ")).isInstanceOf(InvalidMcpInputException.class);
		repository.found = false;
		assertThatThrownBy(() -> adapter.get("project-1", "other-file")).isInstanceOf(InvalidMcpInputException.class);
	}

	private static final class FakeRepository implements LookupParsedSourceTemplatesUseCase {
		private String projectId;
		private String fileId;
		private String kind;
		private String keyword;
		private int limit;
		private boolean found = true;

		@Override
		public List<ParsedSourceTemplate> search(String projectId, String kind, String keyword, int limit) {
			this.projectId = projectId;
			this.kind = kind;
			this.keyword = keyword;
			this.limit = limit;
			return List.of(new ParsedSourceTemplate("SourceTemplate:bundle:0", "bundle", "Standard",
				"OrderService.java", "SERVICE", "com.example", "[]", null));
		}

		@Override
		public ParsedSourceTemplate find(String projectId, String fileId) {
			this.projectId = projectId;
			this.fileId = fileId;
			if (!found) return null;
			return new ParsedSourceTemplate(fileId, "bundle", "Standard", "OrderService.java", "SERVICE",
				"com.example", "[]", "class OrderService {}");
		}
	}
}
