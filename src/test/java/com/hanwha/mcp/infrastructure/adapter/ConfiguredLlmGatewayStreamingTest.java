package com.hanwha.mcp.infrastructure.adapter;

import com.hanwha.mcp.domain.model.LlmRuntimeConfiguration;
import com.hanwha.mcp.domain.model.LlmRuntimeConfiguration.ProviderConfiguration;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;

class ConfiguredLlmGatewayStreamingTest {
    @Test void capturesOpenAiUsageFromCompletedEvent() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/responses",exchange->{
            exchange.getRequestBody().readAllBytes();
            exchange.getResponseHeaders().add("Content-Type","text/event-stream");
            exchange.sendResponseHeaders(200,0);
            try(var output=exchange.getResponseBody()) {
                output.write("event: response.output_text.delta\ndata: {\"delta\":\"답변\"}\n\n"
                    .getBytes(StandardCharsets.UTF_8));
                output.write("event: response.completed\ndata: {\"response\":{\"usage\":{\"input_tokens\":31,\"output_tokens\":8,\"input_tokens_details\":{\"cached_tokens\":5},\"output_tokens_details\":{\"reasoning_tokens\":2}}}}\n\n"
                    .getBytes(StandardCharsets.UTF_8));
            }
            exchange.close();
        });
        server.start();
        try {
            var configuration=new LlmRuntimeConfiguration("openai",false,"gemini",
                new ProviderConfiguration("test-key","openai-test",
                    "http://127.0.0.1:"+server.getAddress().getPort()),null);
            var response=new ConfiguredLlmGateway(configuration,RestClient.builder())
                .generateStreaming("prompt","",part->{});
            assertThat(response.content()).isEqualTo("답변");
            assertThat(response.usage().inputTokens()).isEqualTo(31);
            assertThat(response.usage().outputTokens()).isEqualTo(8);
            assertThat(response.usage().cachedInputTokens()).isEqualTo(5);
            assertThat(response.usage().reasoningTokens()).isEqualTo(2);
        } finally { server.stop(0); }
    }

    @Test void emitsGeminiDeltasBeforeProviderCompletes() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var firstDelta=new CountDownLatch(1);
        var early=new AtomicBoolean();
        server.createContext("/v1beta/models/gemini-test:streamGenerateContent",exchange->{
            assertThat(exchange.getRequestURI().getQuery()).isEqualTo("alt=sse");
            exchange.getRequestBody().readAllBytes();
            exchange.getResponseHeaders().add("Content-Type","text/event-stream");
            exchange.sendResponseHeaders(200,0);
            var output=exchange.getResponseBody();
            output.write("data: {\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"안\"}]}}]}\n\n"
                .getBytes(StandardCharsets.UTF_8));
            output.flush();
            try { early.set(firstDelta.await(5,TimeUnit.SECONDS)); }
            catch(InterruptedException exception) { Thread.currentThread().interrupt(); }
            output.write("data: {\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"녕\"}]}}],\"usageMetadata\":{\"promptTokenCount\":21,\"candidatesTokenCount\":4,\"cachedContentTokenCount\":2,\"thoughtsTokenCount\":1}}\n\n"
                .getBytes(StandardCharsets.UTF_8));
            output.close(); exchange.close();
        });
        server.start();
        try {
            var configuration=new LlmRuntimeConfiguration("gemini",false,"openai",null,
                new ProviderConfiguration("test-key","gemini-test",
                    "http://127.0.0.1:"+server.getAddress().getPort()));
            var gateway=new ConfiguredLlmGateway(configuration,RestClient.builder());
            List<String> deltas=new ArrayList<>();

            var response=gateway.generateStreaming("prompt","",part->{deltas.add(part);firstDelta.countDown();});

            assertThat(early).isTrue();
            assertThat(deltas).containsExactly("안","녕");
            assertThat(response.content()).isEqualTo("안녕");
            assertThat(response.usage().inputTokens()).isEqualTo(21);
            assertThat(response.usage().outputTokens()).isEqualTo(4);
            assertThat(response.usage().cachedInputTokens()).isEqualTo(2);
            assertThat(response.usage().reasoningTokens()).isEqualTo(1);
        } finally { server.stop(0); }
    }
}
