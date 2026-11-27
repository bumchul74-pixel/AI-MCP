package com.hanwha.mcp.infrastructure.adapter;

import com.hanwha.mcp.bootstrap.config.SourceTemplateDataSourceProperties;
import com.hanwha.mcp.domain.model.ParsedSourceTemplate;
import com.hanwha.mcp.domain.repository.ParsedSourceTemplateRepository;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcParsedSourceTemplateRepository implements ParsedSourceTemplateRepository {
	private static final String COLUMNS = "f.id, f.bundle_id, b.name AS bundle_name, f.path_template, f.kind, f.package_name, f.symbols_json";
	private static final String FROM = " FROM source_template_file f JOIN source_template_bundle b ON b.id = f.bundle_id AND b.tenant = f.tenant AND b.project_id = f.project_id WHERE f.tenant = ? AND f.project_id = ? AND f.parse_status = 'PARSED'";
	private final SourceTemplateDataSourceProperties properties;

	public JdbcParsedSourceTemplateRepository(SourceTemplateDataSourceProperties properties) {
		this.properties = properties;
	}

	@Override
	public List<ParsedSourceTemplate> search(String projectId, String kind, String keyword, int limit) {
		String sql = "SELECT " + COLUMNS + FROM
			+ (kind.equals("ALL") ? "" : kind.equals("MAPPER") ? " AND f.kind IN ('MAPPER_JAVA', 'MAPPER_XML')" : " AND f.kind = ?")
			+ (keyword.isEmpty() ? "" : " AND (position(? in lower(f.path_template)) > 0 OR position(? in lower(f.package_name)) > 0 OR position(? in lower(f.symbols_json)) > 0)")
			+ " ORDER BY b.created_at DESC, f.id LIMIT ?";
		try (Connection connection = openConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
			int index = scope(statement, projectId);
			if (!kind.equals("ALL") && !kind.equals("MAPPER")) statement.setString(index++, kind);
			if (!keyword.isEmpty()) {
				statement.setString(index++, keyword);
				statement.setString(index++, keyword);
				statement.setString(index++, keyword);
			}
			statement.setInt(index, limit);
			statement.setQueryTimeout(5);
			List<ParsedSourceTemplate> results = new ArrayList<>();
			try (ResultSet rows = statement.executeQuery()) {
				while (rows.next()) results.add(map(rows, null));
			}
			return List.copyOf(results);
		} catch (SQLException exception) {
			throw new IllegalStateException("파싱된 소스 템플릿을 조회하지 못했습니다.", exception);
		}
	}

	@Override
	public ParsedSourceTemplate find(String projectId, String fileId) {
		String sql = "SELECT " + COLUMNS + ", f.content_template" + FROM + " AND f.id = ?";
		try (Connection connection = openConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
			int index = scope(statement, projectId);
			statement.setString(index, fileId);
			statement.setQueryTimeout(5);
			try (ResultSet rows = statement.executeQuery()) {
				if (!rows.next()) return null;
				String content = rows.getString("content_template");
				if (content != null && content.length() > 262_144)
					throw new IllegalStateException("템플릿 원문이 MCP 응답 크기 제한을 초과했습니다.");
				return map(rows, content);
			}
		} catch (SQLException exception) {
			throw new IllegalStateException("소스 템플릿 원문을 조회하지 못했습니다.", exception);
		}
	}

	private Connection openConnection() throws SQLException {
		if (blank(properties.url()) || blank(properties.username()) || blank(properties.tenant()))
			throw new IllegalStateException("MCP_SOURCE_TEMPLATE_DB_URL, USERNAME, TENANT를 설정해야 합니다.");
		Connection connection = DriverManager.getConnection(properties.url(), properties.username(), properties.password());
		connection.setReadOnly(true);
		return connection;
	}

	private int scope(PreparedStatement statement, String projectId) throws SQLException {
		statement.setString(1, properties.tenant());
		statement.setString(2, projectId);
		return 3;
	}

	private ParsedSourceTemplate map(ResultSet row, String content) throws SQLException {
		return new ParsedSourceTemplate(row.getString("id"), row.getString("bundle_id"),
			row.getString("bundle_name"), row.getString("path_template"), row.getString("kind"),
			row.getString("package_name"), row.getString("symbols_json"), content);
	}

	private boolean blank(String value) {
		return value == null || value.isBlank();
	}
}
