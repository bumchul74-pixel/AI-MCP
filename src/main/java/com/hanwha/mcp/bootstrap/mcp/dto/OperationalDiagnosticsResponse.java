package com.hanwha.mcp.bootstrap.mcp.dto;

import java.util.List;
import java.util.Map;

public record OperationalDiagnosticsResponse(String status, String asOf, String coverage,
    long failureCount, List<Map<String, Object>> findings) { }
