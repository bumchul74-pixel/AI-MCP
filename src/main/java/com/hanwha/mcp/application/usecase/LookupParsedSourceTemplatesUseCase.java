package com.hanwha.mcp.application.usecase;

import com.hanwha.mcp.domain.model.ParsedSourceTemplate;
import java.util.List;

public interface LookupParsedSourceTemplatesUseCase {
	List<ParsedSourceTemplate> search(String projectId, String kind, String keyword, int limit);
	ParsedSourceTemplate find(String projectId, String fileId);
}
