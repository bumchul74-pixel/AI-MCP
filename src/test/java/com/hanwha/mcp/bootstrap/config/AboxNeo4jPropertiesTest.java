package com.hanwha.mcp.bootstrap.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;

class AboxNeo4jPropertiesTest {

	@Test
	void defaultsConnectionValues() {
		var properties = new AboxNeo4jProperties(null, " ", null, null, null);

		assertThat(properties.uri()).isEqualTo("bolt://localhost:7687");
		assertThat(properties.username()).isEqualTo("neo4j");
		assertThat(properties.password()).isNull();
		assertThat(properties.database()).isEqualTo("neo4j");
		assertThat(properties.queryTimeout()).isEqualTo(Duration.ofSeconds(30));
	}

	@Test
	void trimsConfiguredValuesAndPreservesPassword() {
		var properties = new AboxNeo4jProperties(
			" neo4j+s://abox.example:7687 ", " abox-reader ", " secret ", " abox ", Duration.ofSeconds(5));

		assertThat(properties.uri()).isEqualTo("neo4j+s://abox.example:7687");
		assertThat(properties.username()).isEqualTo("abox-reader");
		assertThat(properties.password()).isEqualTo(" secret ");
		assertThat(properties.database()).isEqualTo("abox");
		assertThat(properties.queryTimeout()).isEqualTo(Duration.ofSeconds(5));
	}

	@Test
	void rejectsNonPositiveTimeout() {
		assertThatThrownBy(() -> new AboxNeo4jProperties(null, null, null, null, Duration.ZERO))
			.isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("queryTimeout must be positive");
	}
}
