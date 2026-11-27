package com.hanwha.mcp.application.service;

import com.hanwha.mcp.application.usecase.LookupParsedSourceTemplatesUseCase;
import com.hanwha.mcp.domain.model.ParsedSourceTemplate;
import com.hanwha.mcp.domain.repository.ParsedSourceTemplateRepository;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class LookupParsedSourceTemplatesService implements LookupParsedSourceTemplatesUseCase {
	private final ParsedSourceTemplateRepository repository;

	public LookupParsedSourceTemplatesService(ParsedSourceTemplateRepository repository) {
		this.repository = repository;
	}

	@Override
	public List<ParsedSourceTemplate> search(String projectId, String kind, String keyword, int limit) {
		return repository.search(projectId, kind, keyword, limit);
	}

	@Override
	public ParsedSourceTemplate find(String projectId, String fileId) {
		return repository.find(projectId, fileId);
	}
}
