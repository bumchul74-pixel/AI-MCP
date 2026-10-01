package com.hanwha.mcp.bootstrap.mcp;

import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.annotation.McpTool;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OperationalDiagnosticsMcpAdapterTest {
    private final OperationalDiagnosticsMcpAdapter adapter = new OperationalDiagnosticsMcpAdapter(new ObjectMapper());

    @Test void countsPersistedFailuresAndKeepsEvidence() throws Exception {
        String snapshot = """
            {"asOf":"2026-10-01T10:00:00","coverage":"LATEST_24H_MAX_100","events":[
              {"system":"BATCH_AGENT","executionId":"run-1","taskId":"task-1",
               "status":"FAILED","errorCode":"AGENT_TIMEOUT","occurredAt":"2026-10-01T09:00:00"},
              {"system":"AI_WORKFLOW","executionId":"run-2","status":"SUCCEEDED",
               "occurredAt":"2026-10-01T09:10:00"}]}
            """;
        var result = adapter.diagnose(snapshot);
        assertThat(result.status()).isEqualTo("ERROR");
        assertThat(result.failureCount()).isEqualTo(1);
        assertThat(result.findings()).hasSize(2);
        assertThat(result.findings().getFirst().errorCode()).isEqualTo("AGENT_TIMEOUT");
        McpTool tool = OperationalDiagnosticsMcpAdapter.class
            .getMethod("diagnose", String.class).getAnnotation(McpTool.class);
        assertThat(tool.annotations().readOnlyHint()).isTrue();
    }

    @Test void doesNotClaimSystemHealthFromEmptyBoundedSnapshot() {
        var result = adapter.diagnose("""
            {"asOf":"2026-10-01T10:00:00","coverage":"LATEST_24H_MAX_100","events":[]}
            """);
        assertThat(result.status()).isEqualTo("NO_RECORDED_FAILURE");
        assertThat(result.coverage()).isEqualTo("LATEST_24H_MAX_100");
    }

    @Test void rejectsMalformedAndOversizedEvents() {
        assertThatThrownBy(() -> adapter.diagnose("{\"events\":[]}"))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> adapter.diagnose("""
            {"asOf":"today","events":[{"system":"X","executionId":"Y",
              "status":"BOGUS","occurredAt":"today"}]}
            """))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
