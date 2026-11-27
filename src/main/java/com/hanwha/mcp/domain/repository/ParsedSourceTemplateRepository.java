package com.hanwha.mcp.domain.repository;

import java.util.List;
import com.hanwha.mcp.domain.model.ParsedSourceTemplate;

public interface ParsedSourceTemplateRepository {
	List<ParsedSourceTemplate> search(String projectId, String kind, String keyword, int limit);
	ParsedSourceTemplate find(String projectId, String fileId);
}
