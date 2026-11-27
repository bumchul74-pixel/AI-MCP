package com.hanwha.mcp.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.hanwha.mcp.domain.model.LlmRuntimeConfiguration;
import com.hanwha.mcp.domain.model.LlmRuntimeConfiguration.ProviderConfiguration;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;

class ConfiguredLlmGatewayLoggingTest {
	@Test
	void logsHttpStatusAndExceptionTypeWithoutProviderContentOrCredentials() throws Exception {
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/v1beta/models/gemini-test:generateContent", exchange -> {
			byte[] body = "{\"error\":\"secret response body\"}".getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(400, body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		var logger = (Logger) LoggerFactory.getLogger(ConfiguredLlmGateway.class);
		var appender = new ListAppender<ILoggingEvent>();
		appender.start();
		logger.addAppender(appender);
		server.start();
		try {
			var configuration = new LlmRuntimeConfiguration("gemini", false, "openai", null,
				new ProviderConfiguration("secret-api-key", "gemini-test",
					"http://127.0.0.1:" + server.getAddress().getPort()));
			var gateway = new ConfiguredLlmGateway(configuration, RestClient.builder());

			assertThatThrownBy(() -> gateway.generate("sensitive prompt", ""))
				.hasMessage("LLM provider request failed: gemini");
			String messages = appender.list.stream().map(ILoggingEvent::getFormattedMessage)
				.collect(Collectors.joining("\n"));
			assertThat(messages).contains("provider=gemini", "exceptionType=BadRequest", "httpStatus=400")
				.doesNotContain("secret-api-key", "secret response body", "sensitive prompt");
		}
		finally {
			logger.detachAppender(appender);
			appender.stop();
			server.stop(0);
		}
	}
}
