package com.hanwha.mcp.domain.repository;

import com.hanwha.mcp.domain.model.JsonFileDocument;
import com.hanwha.mcp.domain.model.JsonFileWriteResult;

public interface JsonFileGateway {

	JsonFileWriteResult write(String relativePath, String json, boolean overwrite, boolean prettyPrint);

	JsonFileDocument read(String relativePath);
}
