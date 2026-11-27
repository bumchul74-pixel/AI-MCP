package com.hanwha.mcp.domain.model;

public record LlmUsage(Long inputTokens, Long outputTokens, Long cachedInputTokens, Long reasoningTokens) { }
