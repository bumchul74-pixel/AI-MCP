package com.hanwha.mcp.application.usecase;

import com.hanwha.mcp.domain.model.JsonFileDocument;

public interface ReadJsonFileUseCase {

	JsonFileDocument read(String relativePath);
}
