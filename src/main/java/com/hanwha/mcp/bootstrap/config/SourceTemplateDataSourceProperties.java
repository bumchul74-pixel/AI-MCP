package com.hanwha.mcp.bootstrap.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "mcp.source-templates.datasource")
public record SourceTemplateDataSourceProperties(String url, String username, String password, String tenant) {
}
