package com.hanwha.mcp.bootstrap.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.hanwha.mcp.application.usecase.GenerateLlmResponseUseCase;
import com.hanwha.mcp.bootstrap.AiMcpApplication;
import com.hanwha.mcp.domain.model.LlmGeneration;
import com.hanwha.mcp.domain.model.LlmUsage;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(classes = AiMcpApplication.class,
	webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
	properties = "spring.ai.mcp.client.enabled=false")
class LlmGenerationMcpOutputIntegrationTest {
	@LocalServerPort int port;
	@MockitoBean GenerateLlmResponseUseCase useCase;
	@Autowired ObjectMapper mapper;

	@Test
	void bothLlmToolsReturnStructuredOutputWhenOptionalUsageCountersAreMissing() throws Exception {
		var result = new LlmGeneration("generated", "gemini", "gemini-test",
			new LlmUsage(100L, 20L, null, null));
		when(useCase.generate(any())).thenReturn(result);
		when(useCase.generateStreaming(any(), any())).thenReturn(result);
		try (HttpClient client = HttpClient.newHttpClient()) {
			HttpResponse<String> initialized = post(client, null,
				"{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2025-06-18\",\"capabilities\":{},\"clientInfo\":{\"name\":\"test\",\"version\":\"1\"}}}");
			assertThat(initialized.statusCode()).isEqualTo(200);
			String session = initialized.headers().firstValue("mcp-session-id").orElseThrow();
			post(client, session, "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}");

			for (String tool : new String[]{"generate_llm_response", "generate_llm_response_stream"}) {
				var called = post(client, session, "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\",\"params\":{\"name\":\"" + tool + "\",\"arguments\":{\"prompt\":\"question\"}}}");
				assertThat(called.statusCode()).isEqualTo(200);
				JsonNode response = payload(called.body()).path("result");
				assertThat(response.path("isError").asBoolean(false)).isFalse();
				JsonNode content = response.path("structuredContent");
				assertThat(content.path("content").asText()).isEqualTo("generated");
				assertThat(content.path("usage").path("inputTokens").asLong()).isEqualTo(100L);
				assertThat(content.path("usage").has("cachedInputTokens")).isFalse();
			}
		}
	}

	private HttpResponse<String> post(HttpClient client, String session, String body) throws Exception {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/mcp"))
			.header("Content-Type", "application/json")
			.header("Accept", "application/json, text/event-stream")
			.header("MCP-Protocol-Version", "2025-06-18");
		if (session != null) request.header("Mcp-Session-Id", session);
		return client.send(request.POST(HttpRequest.BodyPublishers.ofString(body)).build(),
			HttpResponse.BodyHandlers.ofString());
	}

	private JsonNode payload(String body) {
		String json = body.lines().filter(line -> line.startsWith("data:"))
			.map(line -> line.substring(5).trim()).findFirst().orElse(body);
		return mapper.readTree(json);
	}
}
