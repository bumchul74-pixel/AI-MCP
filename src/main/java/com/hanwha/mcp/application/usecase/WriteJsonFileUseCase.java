package com.hanwha.mcp.application.usecase;

import com.hanwha.mcp.application.dto.WriteJsonFileCommand;
import com.hanwha.mcp.domain.model.JsonFileWriteResult;

public interface WriteJsonFileUseCase {

	JsonFileWriteResult write(WriteJsonFileCommand command);
}
