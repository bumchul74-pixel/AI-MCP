package com.hanwha.mcp.application.service;

import com.hanwha.mcp.application.dto.WriteJsonFileCommand;
import com.hanwha.mcp.application.usecase.ReadJsonFileUseCase;
import com.hanwha.mcp.application.usecase.WriteJsonFileUseCase;
import com.hanwha.mcp.domain.model.JsonFileDocument;
import com.hanwha.mcp.domain.model.JsonFileWriteResult;
import com.hanwha.mcp.domain.repository.JsonFileGateway;

public class JsonFileService implements WriteJsonFileUseCase, ReadJsonFileUseCase {

	private final JsonFileGateway gateway;

	public JsonFileService(JsonFileGateway gateway) {
		this.gateway = gateway;
	}

	@Override
	public JsonFileWriteResult write(WriteJsonFileCommand command) {
		if (command == null || command.json() == null) {
			throw new IllegalArgumentException("jsonData is required");
		}
		String path = validatePath(command.relativePath());
		boolean overwrite = Boolean.TRUE.equals(command.overwrite());
		boolean prettyPrint = command.prettyPrint() == null || command.prettyPrint();
		return this.gateway.write(path, command.json(), overwrite, prettyPrint);
	}

	@Override
	public JsonFileDocument read(String relativePath) {
		return this.gateway.read(validatePath(relativePath));
	}

	private String validatePath(String relativePath) {
		if (relativePath == null || relativePath.isBlank()) {
			throw new IllegalArgumentException("relativePath must not be blank");
		}
		if (relativePath.length() > 512) {
			throw new IllegalArgumentException("relativePath must be at most 512 characters");
		}
		if (relativePath.chars().anyMatch(Character::isISOControl)) {
			throw new IllegalArgumentException("relativePath must not contain control characters");
		}
		if (!relativePath.toLowerCase(java.util.Locale.ROOT).endsWith(".json")) {
			throw new IllegalArgumentException("relativePath must end with .json");
		}
		return relativePath.trim();
	}
}
