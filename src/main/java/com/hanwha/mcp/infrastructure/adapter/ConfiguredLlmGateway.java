package com.hanwha.mcp.infrastructure.adapter;

import com.hanwha.mcp.domain.model.LlmGeneration;
import com.hanwha.mcp.domain.model.LlmRuntimeConfiguration;
import com.hanwha.mcp.domain.repository.LlmGateway;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

public class ConfiguredLlmGateway implements LlmGateway {
	private static final Logger log = LoggerFactory.getLogger(ConfiguredLlmGateway.class);

	private final LlmRuntimeConfiguration configuration;
	private final RestClient.Builder restClientBuilder;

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
			return new LlmGeneration(extractOpenAiText(response), "openai", openAi.model());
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
			return new LlmGeneration(extractGeminiText(response), "gemini", gemini.model());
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
		log.warn("llm_provider_call_failed provider={} rateLimited={}", provider, rateLimited);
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
