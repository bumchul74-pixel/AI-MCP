package com.hanwha.mcp.infrastructure.adapter;

import com.hanwha.mcp.bootstrap.config.RagSearchProperties;
import com.hanwha.mcp.domain.model.RagSearchResult;
import com.hanwha.mcp.domain.repository.RagSearchGateway;
import java.util.LinkedHashMap;
import java.util.List;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

public class RestRagSearchGateway implements RagSearchGateway {
	private final RagSearchProperties properties;
	private final RestClient restClient;

	public RestRagSearchGateway(RagSearchProperties properties, RestClient.Builder builder) {
		this.properties = properties;
		this.restClient = builder.build();
	}

	@Override
	public RagSearchResult search(String query, int topK, String projectId) {
		if (this.properties.searchUrl() == null || this.properties.searchUrl().isBlank()) {
			throw new IllegalStateException("RAG search URL is not configured");
		}
		var body = new LinkedHashMap<String, Object>();
		body.put("query", query);
		body.put("top_k", topK);
		body.put("projectId", projectId);
		try {
			RagSearchResult result = this.restClient.post()
				.uri(this.properties.searchUrl())
				.body(body)
				.retrieve()
				.body(RagSearchResult.class);
			if (result == null) throw new IllegalStateException("RAG search returned no response");
			return new RagSearchResult(
				result.documents() == null ? List.of() : result.documents(),
				result.chunks() == null ? List.of() : result.chunks());
		}
		catch (RestClientResponseException exception) {
			throw new IllegalStateException("RAG search request was rejected", exception);
		}
		catch (RestClientException exception) {
			throw new IllegalStateException("RAG search service is unavailable", exception);
		}
	}
}
