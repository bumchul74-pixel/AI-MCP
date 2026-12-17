package com.hanwha.mcp.infrastructure.adapter;

import java.time.temporal.TemporalAccessor;
import java.time.temporal.TemporalAmount;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.hanwha.mcp.bootstrap.config.AboxNeo4jProperties;
import com.hanwha.mcp.domain.model.AboxCypherExecution;
import com.hanwha.mcp.domain.repository.AboxCypherRepository;
import org.neo4j.driver.AccessMode;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.neo4j.driver.SessionConfig;
import org.neo4j.driver.TransactionConfig;
import org.neo4j.driver.types.Entity;
import org.neo4j.driver.types.Node;
import org.neo4j.driver.types.Path;
import org.neo4j.driver.types.Point;
import org.neo4j.driver.types.Relationship;

public class Neo4jAboxCypherRepository implements AboxCypherRepository, AutoCloseable {

	private final Driver driver;
	private final String database;
	private final TransactionConfig transactionConfig;

	public Neo4jAboxCypherRepository(AboxNeo4jProperties properties) {
		this(
			GraphDatabase.driver(
				properties.uri(),
				AuthTokens.basic(properties.username(), properties.password() == null ? "" : properties.password())),
			properties.database(),
			TransactionConfig.builder().withTimeout(properties.queryTimeout()).build());
	}

	Neo4jAboxCypherRepository(Driver driver, String database, TransactionConfig transactionConfig) {
		this.driver = driver;
		this.database = database;
		this.transactionConfig = transactionConfig;
	}

	@Override
	public AboxCypherExecution executeRead(String cypher, Map<String, Object> parameters, int maxRecords) {
		var sessionConfig = SessionConfig.builder()
			.withDatabase(this.database)
			.withDefaultAccessMode(AccessMode.READ)
			.build();
		try (var session = this.driver.session(sessionConfig)) {
			return session.executeRead(transaction -> {
				var result = transaction.run(cypher, parameters);
				var columns = List.copyOf(result.keys());
				var records = new ArrayList<Map<String, Object>>();
				while (result.hasNext() && records.size() <= maxRecords) {
					records.add(result.next().asMap(value -> toJsonValue(value.asObject())));
				}
				boolean truncated = records.size() > maxRecords;
				if (truncated) {
					records.removeLast();
				}
				return new AboxCypherExecution(this.database, columns, records, truncated);
			}, this.transactionConfig);
		}
		catch (RuntimeException exception) {
			throw new IllegalStateException("Unable to execute read-only Cypher against A-BOX Neo4j", exception);
		}
	}

	@Override
	public void close() {
		this.driver.close();
	}

	private static Object toJsonValue(Object value) {
		if (value == null || value instanceof String || value instanceof Number || value instanceof Boolean) {
			return value;
		}
		if (value instanceof byte[] bytes) {
			return Base64.getEncoder().encodeToString(bytes);
		}
		if (value instanceof Node node) {
			var result = entity(node);
			result.put("labels", toList(node.labels()));
			return result;
		}
		if (value instanceof Relationship relationship) {
			var result = entity(relationship);
			result.put("type", relationship.type());
			result.put("startNodeElementId", relationship.startNodeElementId());
			result.put("endNodeElementId", relationship.endNodeElementId());
			return result;
		}
		if (value instanceof Path path) {
			var result = new LinkedHashMap<String, Object>();
			result.put("nodes", toList(path.nodes()));
			result.put("relationships", toList(path.relationships()));
			return result;
		}
		if (value instanceof Map<?, ?> map) {
			var result = new LinkedHashMap<String, Object>();
			map.forEach((key, item) -> result.put(String.valueOf(key), toJsonValue(item)));
			return result;
		}
		if (value instanceof Iterable<?> iterable) {
			return toList(iterable);
		}
		if (value instanceof TemporalAccessor || value instanceof TemporalAmount || value instanceof Point) {
			return value.toString();
		}
		return String.valueOf(value);
	}

	private static LinkedHashMap<String, Object> entity(Entity entity) {
		var result = new LinkedHashMap<String, Object>();
		result.put("elementId", entity.elementId());
		result.put("properties", toJsonValue(entity.asMap()));
		return result;
	}

	private static List<Object> toList(Iterable<?> values) {
		var result = new ArrayList<>();
		values.forEach(value -> result.add(toJsonValue(value)));
		return result;
	}
}
