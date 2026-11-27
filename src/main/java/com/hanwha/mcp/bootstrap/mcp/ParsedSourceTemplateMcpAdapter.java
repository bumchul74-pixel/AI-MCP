package com.hanwha.mcp.bootstrap.mcp;

import com.hanwha.mcp.common.exception.InvalidMcpInputException;
import com.hanwha.mcp.application.usecase.LookupParsedSourceTemplatesUseCase;
import com.hanwha.mcp.bootstrap.mcp.dto.ParsedSourceTemplateToolResponse;
import com.hanwha.mcp.domain.model.ParsedSourceTemplate;
import java.util.Locale;
import java.util.Set;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

@Component
public class ParsedSourceTemplateMcpAdapter {
	private static final Set<String> KINDS = Set.of("ALL", "CONTROLLER", "SERVICE", "MAPPER", "MAPPER_JAVA", "MAPPER_XML", "DTO", "DOMAIN");
	private final LookupParsedSourceTemplatesUseCase useCase;

	public ParsedSourceTemplateMcpAdapter(LookupParsedSourceTemplatesUseCase useCase) {
		this.useCase = useCase;
	}

	@McpTool(name = "search_parsed_source_templates", title = "Search Parsed Source Templates",
		description = "Searches parsed Java and MyBatis mapper templates for source generation within the configured tenant and specified project. Returns metadata, not full source.",
		annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false),
		generateOutputSchema = true)
	public ParsedSourceTemplateToolResponse.SearchResults search(
			@McpToolParam(required = true, description = "Project ID of the source templates.") String projectId,
			@McpToolParam(required = false, description = "ALL, CONTROLLER, SERVICE, MAPPER (Java and XML), MAPPER_JAVA, MAPPER_XML, DTO, or DOMAIN.") String kind,
			@McpToolParam(required = false, description = "Case-insensitive substring in path, package, or parsed symbols.") String keyword,
			@McpToolParam(required = false, description = "Maximum matches, 1 to 20; defaults to 10.") Integer limit) {
		String selectedKind = kind == null || kind.isBlank() ? "ALL" : kind.trim().toUpperCase(Locale.ROOT);
		if (!KINDS.contains(selectedKind)) throw new InvalidMcpInputException("지원하지 않는 소스 유형입니다.");
		String selectedKeyword = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
		if (selectedKeyword.length() > 100) throw new InvalidMcpInputException("검색어는 100자 이하여야 합니다.");
		int selectedLimit = limit == null ? 10 : limit;
		if (selectedLimit < 1 || selectedLimit > 20) throw new InvalidMcpInputException("조회 개수는 1~20이어야 합니다.");
		return ParsedSourceTemplateToolResponse.SearchResults.from(
			useCase.search(project(projectId), selectedKind, selectedKeyword, selectedLimit));
	}

	@McpTool(name = "get_parsed_source_template", title = "Get Parsed Source Template",
		description = "Returns the complete original source and parsed metadata for one parsed template file scoped to the configured tenant and specified project.",
		annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true, openWorldHint = false),
		generateOutputSchema = true)
	public ParsedSourceTemplateToolResponse get(
			@McpToolParam(required = true, description = "Project ID of the source template.") String projectId,
			@McpToolParam(required = true, description = "Exact file ID returned by search_parsed_source_templates.") String fileId) {
		if (fileId == null || fileId.isBlank() || fileId.length() > 200)
			throw new InvalidMcpInputException("유효한 템플릿 파일 ID를 입력하세요.");
		ParsedSourceTemplate result = useCase.find(project(projectId), fileId.trim());
		if (result == null) throw new InvalidMcpInputException("해당 프로젝트에서 파싱된 템플릿 파일을 찾을 수 없습니다.");
		return ParsedSourceTemplateToolResponse.from(result);
	}

	private String project(String projectId) {
		if (projectId == null || projectId.isBlank() || projectId.length() > 36)
			throw new InvalidMcpInputException("유효한 프로젝트 ID를 입력하세요.");
		return projectId.trim();
	}
}
