package com.hanwha.mcp.bootstrap.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import com.hanwha.mcp.bootstrap.AiMcpApplication;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(classes=AiMcpApplication.class,webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties="spring.ai.mcp.client.enabled=false")
class OperationalDiagnosticsMcpOutputIntegrationTest {
    @LocalServerPort int port;
    @Autowired ObjectMapper mapper;

    @Test void sparseErrorFindingPassesMcpOutputValidation() throws Exception {
        try(HttpClient client=HttpClient.newHttpClient()) {
            var initialized=post(client,null,"""
                {"jsonrpc":"2.0","id":1,"method":"initialize","params":
                {"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"test","version":"1"}}}
                """);
            assertThat(initialized.statusCode()).isEqualTo(200);
            String session=initialized.headers().firstValue("mcp-session-id").orElseThrow();
            post(client,session,"{"+"\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}");
            String snapshot="""
                {"asOf":"2026-11-03T15:00:00","events":[{"system":"APPLICATION_ERROR",
                "executionId":"error-1","status":"FAILED","occurredAt":"2026-11-03T14:59:00",
                "errorCode":"MCP_TOOL_ERROR"}]}
                """;
            String request=mapper.writeValueAsString(mapper.createObjectNode().put("jsonrpc","2.0")
                .put("id",2).put("method","tools/call")
                .set("params",mapper.createObjectNode().put("name","diagnose_operational_snapshot")
                    .set("arguments",mapper.createObjectNode().put("snapshot_json",snapshot))));
            JsonNode result=payload(post(client,session,request).body()).path("result");
            assertThat(result.path("isError").asBoolean(false)).isFalse();
            JsonNode finding=result.path("structuredContent").path("findings").get(0);
            assertThat(finding.path("errorCode").asText()).isEqualTo("MCP_TOOL_ERROR");
            assertThat(finding.has("httpStatus")).isFalse();
        }
    }

    private HttpResponse<String> post(HttpClient client,String session,String body) throws Exception {
        var request=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/mcp"))
            .header("Content-Type","application/json")
            .header("Accept","application/json, text/event-stream")
            .header("MCP-Protocol-Version","2025-06-18");
        if(session!=null) request.header("Mcp-Session-Id",session);
        return client.send(request.POST(HttpRequest.BodyPublishers.ofString(body)).build(),
            HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode payload(String body) {
        String json=body.lines().filter(line->line.startsWith("data:"))
            .map(line->line.substring(5).trim()).findFirst().orElse(body);
        return mapper.readTree(json);
    }
}
