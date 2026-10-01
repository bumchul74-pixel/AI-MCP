package com.hanwha.mcp.bootstrap.mcp;

import com.hanwha.mcp.bootstrap.mcp.dto.OperationalDiagnosticsResponse;
import java.util.ArrayList;
import java.util.List;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class OperationalDiagnosticsMcpAdapter {
    private final ObjectMapper mapper;
    public OperationalDiagnosticsMcpAdapter(ObjectMapper mapper) { this.mapper = mapper; }

    @McpTool(name = "diagnose_operational_snapshot", title = "Diagnose Workflow Operations",
        description = "Summarizes a bounded, sanitized snapshot of workflow and batch execution outcomes. Read-only and deterministic; does not read raw logs or call an LLM.",
        annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false,
            idempotentHint = true, openWorldHint = false), generateOutputSchema = true)
    public OperationalDiagnosticsResponse diagnose(
            @McpToolParam(required = true, description = "Sanitized JSON snapshot to analyze; at most 100 events. Results reflect only this supplied snapshot.")
            String snapshot_json) {
        if (snapshot_json == null || snapshot_json.length() > 100_000)
            throw new IllegalArgumentException("Operational snapshot is too large");
        JsonNode root;
        try { root = mapper.readTree(snapshot_json); }
        catch (Exception exception) { throw new IllegalArgumentException("Invalid operational snapshot"); }
        if (!root.isObject() || !root.path("asOf").isTextual() || !root.path("events").isArray()
                || root.path("events").size() > 100)
            throw new IllegalArgumentException("Invalid operational snapshot");
        List<OperationalDiagnosticsResponse.Finding> findings = new ArrayList<>();
        for (JsonNode event : root.path("events")) {
            if (!event.isObject() || !event.path("system").isTextual() || !event.path("executionId").isTextual()
                    || !event.path("status").isTextual() || !event.path("occurredAt").isTextual())
                throw new IllegalArgumentException("Invalid operational event");
            String status = event.path("status").asText();
            if (!List.of("FAILED", "TIMED_OUT", "CANCELLED", "SUCCEEDED", "RUNNING", "QUEUED", "SKIPPED",
                    "WAITING", "WAITING_USER", "CANCELLING").contains(status))
                throw new IllegalArgumentException("Invalid operational status");
            findings.add(new OperationalDiagnosticsResponse.Finding(event.path("system").asText(),
                event.path("executionId").asText(), event.path("taskId").asText(null), status,
                event.path("errorCode").asText(null), event.path("occurredAt").asText()));
        }
        long failures = findings.stream().filter(item -> List.of("FAILED", "TIMED_OUT").contains(item.status())).count();
        String coverage = root.path("coverage").asText("PARTIAL");
        String overall = failures > 0 ? "ERROR" : "NO_RECORDED_FAILURE";
        return new OperationalDiagnosticsResponse(overall, root.path("asOf").asText(), coverage,
            failures, List.copyOf(findings));
    }
}
