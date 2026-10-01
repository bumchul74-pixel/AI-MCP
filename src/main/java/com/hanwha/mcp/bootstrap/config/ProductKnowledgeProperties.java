package com.hanwha.mcp.bootstrap.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "mcp.product-knowledge")
public record ProductKnowledgeProperties(String documentPath) { }
