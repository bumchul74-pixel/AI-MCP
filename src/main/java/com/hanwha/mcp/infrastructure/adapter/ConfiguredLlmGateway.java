package com.hanwha.mcp.infrastructure.adapter;

import com.hanwha.mcp.domain.model.LlmGeneration;
import com.hanwha.mcp.domain.model.LlmUsage;
import com.hanwha.mcp.domain.model.LlmRuntimeConfiguration;
import com.hanwha.mcp.domain.repository.LlmGateway;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class ConfiguredLlmGateway implements LlmGateway {
	private static final Logger log = LoggerFactory.getLogger(ConfiguredLlmGateway.class);

	private final LlmRuntimeConfiguration configuration;
	private final RestClient.Builder restClientBuilder;
	private final ObjectMapper mapper = new ObjectMapper();

	public ConfiguredLlmGateway(LlmRuntimeConfiguration configuration, RestClient.Builder restClientBuilder) {
		this.configuration = configuration;
		this.restClientBuilder = restClientBuilder;
	}

	@Override
	public LlmGeneration generate(String prompt, String context) {
		String primary = providerName(this.configuration.provider());
		try {
			return invoke(primary, prompt, context);
		}
		catch (ProviderCallException exception) {
			if (!exception.rateLimited() || !this.configuration.fallbackEnabled()) {
				throw exception;
			}
			String fallback = providerName(this.configuration.fallbackProvider());
			if (primary.equals(fallback)) {
				throw new IllegalStateException("LLM fallback provider must differ from the primary provider");
			}
			log.warn("llm_rate_limited provider={} fallbackProvider={}", primary, fallback);
			return invoke(fallback, prompt, context);
		}
	}

	@Override
	public LlmGeneration generateStreaming(String prompt, String context, Consumer<String> delta) {
		String primary = providerName(this.configuration.provider());
		boolean[] emitted = {false};
		Consumer<String> forward = part -> {
			if (part != null && !part.isEmpty()) {
				emitted[0] = true;
				delta.accept(part);
			}
		};
		try {
			return invokeStreaming(primary, prompt, context, forward);
		}
		catch (ProviderCallException exception) {
			if (emitted[0] || !exception.rateLimited() || !this.configuration.fallbackEnabled()) throw exception;
			String fallback = providerName(this.configuration.fallbackProvider());
			if (primary.equals(fallback)) throw new IllegalStateException("LLM fallback provider must differ from the primary provider");
			log.warn("llm_rate_limited provider={} fallbackProvider={}", primary, fallback);
			return invokeStreaming(fallback, prompt, context, forward);
		}
	}

	private LlmGeneration invokeStreaming(String provider, String prompt, String context, Consumer<String> delta) {
		return switch (provider) {
			case "openai" -> streamOpenAi(prompt, context, delta);
			case "gemini" -> streamGemini(prompt, context, delta);
			default -> throw new IllegalStateException("Unsupported LLM provider: " + provider);
		};
	}

	private LlmGeneration streamOpenAi(String prompt, String context, Consumer<String> delta) {
		var openAi = this.configuration.openAi();
		validate("OPENAI_API_KEY", openAi.apiKey(), "OpenAI model", openAi.model(), "OpenAI base URL", openAi.baseUrl());
		StringBuilder answer = new StringBuilder();
		boolean[] completed = {false};
		LlmUsage[] usage = {null};
		try {
			this.restClientBuilder.clone().baseUrl(openAi.baseUrl()).build().post()
				.uri("/responses")
				.headers(headers -> headers.setBearerAuth(openAi.apiKey()))
				.body(Map.of("model", openAi.model(), "input", combinedInput(prompt, context), "stream", true))
				.exchange((request, response) -> {
					checkStatus(response.getStatusCode().value());
					readEvents(response.getBody(), (event, data) -> {
						if ("response.output_text.delta".equals(event)) appendDelta(answer, data.path("delta").asText(""), delta);
						else if ("response.completed".equals(event)) {
							completed[0] = true;
							usage[0] = openAiUsage(data.path("response").path("usage"));
						}
						else if ("response.failed".equals(event) || "error".equals(event)) throw new IllegalStateException("LLM stream failed");
					});
					return null;
				});
			if (!completed[0] || answer.isEmpty()) throw new IllegalStateException("LLM stream incomplete");
			return new LlmGeneration(answer.toString(), "openai", openAi.model(), usage[0]);
		}
		catch (StreamHttpException exception) { throw providerFailure("openai", exception.status == 429, exception); }
		catch (RestClientException exception) { throw providerFailure("openai", false, exception); }
	}

	private LlmGeneration streamGemini(String prompt, String context, Consumer<String> delta) {
		var gemini = this.configuration.gemini();
		validate("GEMINI_API_KEY", gemini.apiKey(), "Gemini model", gemini.model(), "Gemini base URL", gemini.baseUrl());
		StringBuilder answer = new StringBuilder();
		LlmUsage[] usage = {null};
		try {
			this.restClientBuilder.clone().baseUrl(gemini.baseUrl()).build().post()
				.uri("/v1beta/models/{model}:streamGenerateContent?alt=sse", gemini.model())
				.headers(headers -> headers.set("x-goog-api-key", gemini.apiKey()))
				.body(Map.of("contents", List.of(Map.of(
					"parts", List.of(Map.of("text", combinedInput(prompt, context)))))))
				.exchange((request, response) -> {
					checkStatus(response.getStatusCode().value());
					readEvents(response.getBody(), (event, data) -> {
						if (data.has("error")) throw new IllegalStateException("LLM stream failed");
						if (data.path("usageMetadata").isObject()) usage[0] = geminiUsage(data.path("usageMetadata"));
						for (JsonNode candidate : data.path("candidates"))
							for (JsonNode part : candidate.path("content").path("parts"))
								if (part.path("text").isTextual()) appendDelta(answer, part.path("text").asText(), delta);
					});
					return null;
				});
			if (answer.isEmpty()) throw new IllegalStateException("LLM stream incomplete");
			return new LlmGeneration(answer.toString(), "gemini", gemini.model(), usage[0]);
		}
		catch (StreamHttpException exception) { throw providerFailure("gemini", exception.status == 429, exception); }
		catch (RestClientException exception) { throw providerFailure("gemini", false, exception); }
	}

	private void checkStatus(int status) {
		if (status < 200 || status >= 300) throw new StreamHttpException(status);
	}

	private void appendDelta(StringBuilder answer, String part, Consumer<String> delta) {
		if (part == null || part.isEmpty()) return;
		if (answer.length() + part.length() > 1_048_576) throw new IllegalStateException("LLM response too large");
		answer.append(part);
		delta.accept(part);
	}

	private void readEvents(InputStream stream, BiConsumer<String, JsonNode> eventConsumer) throws IOException {
		try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
			String line;
			String event = "";
			StringBuilder data = new StringBuilder();
			while ((line = reader.readLine()) != null) {
				if (line.isEmpty()) {
					if (!data.isEmpty()) dispatchEvent(event, data.toString(), eventConsumer);
					event = "";
					data.setLength(0);
				} else if (line.startsWith("event:")) event = line.substring(6).trim();
				else if (line.startsWith("data:")) {
					if (!data.isEmpty()) data.append('\n');
					data.append(line.substring(5).stripLeading());
				}
			}
			if (!data.isEmpty()) dispatchEvent(event, data.toString(), eventConsumer);
		}
	}

	private void dispatchEvent(String event, String data, BiConsumer<String, JsonNode> consumer) {
		if ("[DONE]".equals(data)) return;
		try { consumer.accept(event, mapper.readTree(data)); }
		catch (tools.jackson.core.JacksonException exception) { throw new IllegalStateException("Invalid LLM stream response", exception); }
	}

	private static final class StreamHttpException extends RuntimeException {
		private final int status;
		private StreamHttpException(int status) { super("LLM HTTP status " + status); this.status = status; }
	}

	private LlmGeneration invoke(String provider, String prompt, String context) {
		return switch (provider) {
			case "openai" -> invokeOpenAi(prompt, context);
			case "gemini" -> invokeGemini(prompt, context);
			default -> throw new IllegalStateException("Unsupported LLM provider: " + provider);
		};
	}

	private LlmGeneration invokeOpenAi(String prompt, String context) {
		var openAi = this.configuration.openAi();
		validate("OPENAI_API_KEY", openAi.apiKey(), "OpenAI model", openAi.model(),
			"OpenAI base URL", openAi.baseUrl());
		try {
			JsonNode response = this.restClientBuilder.clone().baseUrl(openAi.baseUrl()).build().post()
				.uri("/responses")
				.headers(headers -> headers.setBearerAuth(openAi.apiKey()))
				.body(Map.of("model", openAi.model(), "input", combinedInput(prompt, context)))
				.retrieve().body(JsonNode.class);
			return new LlmGeneration(extractOpenAiText(response), "openai", openAi.model(),
				openAiUsage(response.path("usage")));
		}
		catch (RestClientResponseException exception) {
			throw providerFailure("openai", exception.getStatusCode().value() == 429, exception);
		}
		catch (RestClientException exception) {
			throw providerFailure("openai", false, exception);
		}
	}

	private LlmGeneration invokeGemini(String prompt, String context) {
		var gemini = this.configuration.gemini();
		validate("GEMINI_API_KEY", gemini.apiKey(), "Gemini model", gemini.model(),
			"Gemini base URL", gemini.baseUrl());
		try {
			JsonNode response = this.restClientBuilder.clone().baseUrl(gemini.baseUrl()).build().post()
				.uri("/v1beta/models/{model}:generateContent", gemini.model())
				.headers(headers -> headers.set("x-goog-api-key", gemini.apiKey()))
				.body(Map.of("contents", List.of(Map.of(
					"parts", List.of(Map.of("text", combinedInput(prompt, context)))))))
				.retrieve().body(JsonNode.class);
			return new LlmGeneration(extractGeminiText(response), "gemini", gemini.model(),
				geminiUsage(response.path("usageMetadata")));
		}
		catch (RestClientResponseException exception) {
			throw providerFailure("gemini", exception.getStatusCode().value() == 429, exception);
		}
		catch (RestClientException exception) {
			throw providerFailure("gemini", false, exception);
		}
	}

	private String combinedInput(String prompt, String context) {
		return "Prompt:\n" + prompt + "\n\nReference Context:\n" + context;
	}

	private LlmUsage openAiUsage(JsonNode usage) {
		if (!usage.isObject()) return null;
		return new LlmUsage(token(usage,"input_tokens"),token(usage,"output_tokens"),
			token(usage.path("input_tokens_details"),"cached_tokens"),
			token(usage.path("output_tokens_details"),"reasoning_tokens"));
	}

	private LlmUsage geminiUsage(JsonNode usage) {
		if (!usage.isObject()) return null;
		return new LlmUsage(token(usage,"promptTokenCount"),token(usage,"candidatesTokenCount"),
			token(usage,"cachedContentTokenCount"),token(usage,"thoughtsTokenCount"));
	}

	private Long token(JsonNode value,String name) {
		JsonNode field=value.path(name);
		return field.isIntegralNumber() && field.asLong()>=0?field.asLong():null;
	}

	private String extractOpenAiText(JsonNode response) {
		if (response == null) return "";
		if (response.path("output_text").isTextual()) return response.path("output_text").asText();
		StringBuilder result = new StringBuilder();
		for (JsonNode output : response.path("output")) {
			for (JsonNode content : output.path("content")) {
				if (content.path("text").isTextual()) append(result, content.path("text").asText());
			}
		}
		return result.toString();
	}

	private String extractGeminiText(JsonNode response) {
		if (response == null) return "";
		StringBuilder result = new StringBuilder();
		for (JsonNode candidate : response.path("candidates")) {
			for (JsonNode part : candidate.path("content").path("parts")) {
				if (part.path("text").isTextual()) append(result, part.path("text").asText());
			}
		}
		return result.toString();
	}

	private void append(StringBuilder target, String value) {
		if (!target.isEmpty()) target.append(System.lineSeparator());
		target.append(value);
	}

	private void validate(String secretName, String secret, String modelName, String model,
			String urlName, String url) {
		if (!StringUtils.hasText(secret)) throw new IllegalStateException(secretName + " is required");
		if (!StringUtils.hasText(model)) throw new IllegalStateException(modelName + " is required");
		if (!StringUtils.hasText(url)) throw new IllegalStateException(urlName + " is required");
	}

	private String providerName(String value) {
		if (!StringUtils.hasText(value)) throw new IllegalStateException("LLM provider is required");
		return value.trim().toLowerCase(Locale.ROOT);
	}

	private ProviderCallException providerFailure(String provider, boolean rateLimited, Exception cause) {
		String httpStatus = cause instanceof RestClientResponseException response
			? Integer.toString(response.getStatusCode().value()) : "none";
		String causeType = cause.getCause() == null ? "none" : cause.getCause().getClass().getSimpleName();
		log.warn("llm_provider_call_failed provider={} rateLimited={} exceptionType={} causeType={} httpStatus={}",
			provider, rateLimited, cause.getClass().getSimpleName(), causeType, httpStatus);
		return new ProviderCallException("LLM provider request failed: " + provider, rateLimited, cause);
	}

	private static final class ProviderCallException extends RuntimeException {
		private final boolean rateLimited;
		private ProviderCallException(String message, boolean rateLimited, Throwable cause) {
			super(message, cause);
			this.rateLimited = rateLimited;
		}
		private boolean rateLimited() { return this.rateLimited; }
	}
}
