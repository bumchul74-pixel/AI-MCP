package com.hanwha.mcp.bootstrap.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "mcp.abox.neo4j")
public record AboxNeo4jProperties(
		String uri,
		String username,
		String password,
		String database,
		Duration queryTimeout) {

	public AboxNeo4jProperties {
		uri = defaultValue(uri, "bolt://localhost:7687");
		username = defaultValue(username, "neo4j");
		database = defaultValue(database, "neo4j");
		queryTimeout = queryTimeout == null ? Duration.ofSeconds(30) : queryTimeout;
		if (queryTimeout.isZero() || queryTimeout.isNegative()) {
			throw new IllegalArgumentException("queryTimeout must be positive");
		}
	}

	private static String defaultValue(String value, String defaultValue) {
		return value == null || value.isBlank() ? defaultValue : value.trim();
	}
}
