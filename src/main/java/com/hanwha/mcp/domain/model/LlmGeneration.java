package com.hanwha.mcp.domain.model;

public record LlmGeneration(String content, String provider, String model, LlmUsage usage) {
    public LlmGeneration(String content, String provider, String model) {
        this(content, provider, model, null);
    }
}
