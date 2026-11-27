package com.hanwha.mcp.infrastructure.adapter;

import com.hanwha.mcp.domain.model.ProductKnowledgeExcerpt;
import com.hanwha.mcp.domain.repository.ProductKnowledgeRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.web.client.RestClient;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

public class WikiVectorProductKnowledgeRepository implements ProductKnowledgeRepository {
    private final ProductKnowledgeRepository fallback;
    private final String endpoint;

    public WikiVectorProductKnowledgeRepository(ProductKnowledgeRepository fallback, String endpoint) {
        this.fallback = fallback;
        this.endpoint = endpoint;
    }

    @Override public List<ProductKnowledgeExcerpt> search(String question, int limit) {
        if (question == null || question.isBlank() || limit <= 0) return List.of();
        try {
            var transport = new SimpleClientHttpRequestFactory();
            transport.setConnectTimeout(3000);
            transport.setReadTimeout(10000);
            Map<?, ?> response = RestClient.builder().requestFactory(transport).build().post().uri(endpoint)
                .body(Map.of("query", question, "top_k", Math.min(limit, 10)))
                .retrieve().body(Map.class);
            if (response == null || !(response.get("chunks") instanceof List<?> chunks)) return fallback.search(question, limit);
            List<ProductKnowledgeExcerpt> results = new ArrayList<>();
            for (Object value : chunks) {
                if (!(value instanceof Map<?, ?> chunk)) continue;
                Object sourceValue = chunk.get("sourceKey");
                Object contentValue = chunk.get("content");
                if (!(sourceValue instanceof String source) || !source.startsWith("wiki:")) continue;
                if (!(contentValue instanceof String content) || content.isBlank()) continue;
                String path = source.substring(5);
                results.add(new ProductKnowledgeExcerpt(path, "현재 구현", content, path));
            }
            return results.isEmpty() ? fallback.search(question, limit) : List.copyOf(results);
        } catch (RuntimeException unavailable) {
            return fallback.search(question, limit);
        }
    }
}
