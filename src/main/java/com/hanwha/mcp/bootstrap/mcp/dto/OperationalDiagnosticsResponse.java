package com.hanwha.mcp.bootstrap.mcp.dto;

import java.util.List;

public record OperationalDiagnosticsResponse(String status, String asOf, String coverage,
    long failureCount, List<Finding> findings) {
    public record Finding(String system, String executionId, String taskId, String status,
        String errorCode, String occurredAt) { }
}
