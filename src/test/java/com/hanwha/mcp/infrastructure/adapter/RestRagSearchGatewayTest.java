package com.hanwha.mcp.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.hanwha.mcp.bootstrap.config.RagSearchProperties;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class RestRagSearchGatewayTest {
	private final ObjectMapper mapper = new ObjectMapper();

	@Test
	void forwardsProviderNeutralRagRequestAndReadsStructuredResponse() throws Exception {
		var received = new AtomicReference<JsonNode>();
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/api/search", exchange -> {
			received.set(this.mapper.readTree(exchange.getRequestBody().readAllBytes()));
			byte[] response = "{\"documents\":[\"match\"],\"chunks\":[]}".getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(200, response.length);
			exchange.getResponseBody().write(response);
			exchange.close();
		});
		server.start();
		try {
			var properties = new RagSearchProperties("http://127.0.0.1:" + server.getAddress().getPort() + "/api/search");
			var gateway = new RestRagSearchGateway(properties, RestClient.builder());

			var result = gateway.search("TestController", 5, "management");

			assertThat(received.get()).isEqualTo(this.mapper.readTree(
				"{\"query\":\"TestController\",\"top_k\":5,\"projectId\":\"management\"}"));
			assertThat(result.documents()).containsExactly("match");
			assertThat(result.chunks()).isEmpty();
		}
		finally {
			server.stop(0);
		}
	}
}
