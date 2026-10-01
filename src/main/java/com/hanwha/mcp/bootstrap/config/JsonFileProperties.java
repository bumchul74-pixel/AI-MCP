package com.hanwha.mcp.bootstrap.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "mcp.json-files")
public record JsonFileProperties(String rootDirectory, long maxFileSizeBytes) {
}
