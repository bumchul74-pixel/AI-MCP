# AI MCP Server

Production-ready Spring Boot MCP server scaffold for Hanwha.

## Stack

- Java 21
- Spring Boot 4.0.6
- Spring AI MCP 2.0.0
- Gradle Wrapper
- JUnit 5
- Micrometer and Spring Boot Actuator

## Architecture

The project follows the repository ADRs and keeps framework concerns outside business logic.

- `bootstrap`: Spring Boot entrypoint, configuration, and inbound MCP adapters
- `application`: use cases, application services, and DTOs
- `domain`: framework-free models and ports
- `infrastructure`: outbound adapters
- `common`: shared error contracts

Dependency direction:

```text
bootstrap -> application
bootstrap -> infrastructure
application -> domain
infrastructure -> domain
```

## MCP Contracts

### Tool: `search_product_knowledge`

Purpose: answers AI-WORKFLOW feature and process questions from the Markdown guide through
AI-MCP's existing `/mcp` endpoint. The Java tool indexes headings and table rows, returns
matching excerpts with `heading`, `status` (`현재 구현` or `후속 제안`), and `source`, and does
not call Gemini, OpenAI, or the Python RAG service. Java fits this tool because AI-MCP's
MCP endpoint and tool validation already run in Java; no separate Python process is needed.

Input:

```json
{"question":"워크플로 등록부터 실패 확인까지 어떻게 하나요?","top_k":3}
```

`question` is required (1–4,000 characters); `top_k` is optional (1–5, default 3).
Output contains a deterministic `answer` and a `sources` array. No match returns an
empty array and a clear no-evidence answer. Invalid input is rejected; an unreadable or
oversized Markdown file returns a safe error without exposing its filesystem path.

Set `PRODUCT_KNOWLEDGE_DOCUMENT_PATH` to the readable `.md` file in deployment. The local
default is `../AI-WORKFLOW/docs/product-specs/product-feature-and-process-guide.md` relative
to the AI-MCP process directory. The tool notices file changes and rebuilds its in-memory
index on the next request. Only this configured file is read; callers cannot submit paths.

Example output:

```json
{"answer":"제품 문서에서 확인한 내용입니다. 실시간 운영 상태는 포함하지 않습니다.\n\n[1] 워크플로 등록부터 실패 확인까지 · 현재 구현\n...\n출처: docs/product-specs/product-feature-and-process-guide.md","sources":[{"heading":"워크플로 등록부터 실패 확인까지","status":"현재 구현","content":"...","source":"docs/product-specs/product-feature-and-process-guide.md"}]}
```

### Tool: `rag_search`

Purpose: searches the configured RAG service through AI-MCP's single `/mcp` endpoint.
AI-MCP forwards the request to `mcp.rag.search-url` and returns normalized
`documents` and `chunks` without logging the query or result body.

Input:

```json
{
  "query": "TestController",
  "top_k": 5,
  "projectId": "management"
}
```

`query` is required and limited to 4,000 characters. `top_k` defaults to `5` and
must be between `1` and `20`. `projectId` is optional and limits results to an
exact project scope. The Tool is advertised as read-only and idempotent. The Python
RAG service must be running before invocation; by default AI-MCP calls
`http://127.0.0.1:8000/api/search`.

### Tool: `generate_llm_response`

Purpose: generates text through the configured Gemini or OpenAI provider. The optional
context is sent as reference material and is not persisted or logged by AI-MCP.

Input:

```json
{
  "prompt": "Explain TestController",
  "context": "Reference source and RAG excerpts"
}
```

`prompt` is required and limited to 16,000 characters. `context` is optional and
limited to 120,000 characters.

Output:

```json
{
  "content": "Generated response",
  "provider": "gemini",
  "model": "gemini-2.5-flash"
}
```

The optional `usage` object contains only token counters reported by the provider; unavailable counters are omitted instead of set to `null`.

Error cases:

- The prompt is blank or exceeds its maximum length.
- The configured provider, model, base URL, or API key is missing.
- The provider rejects the request or cannot be reached.
- The primary provider is rate-limited and no valid fallback is enabled.

Provider credentials must be supplied through environment variables. Prompts,
contexts, API keys, and provider response bodies are not written to application logs.

### Tool: `get_server_info`

Purpose: returns read-only metadata and capabilities for this MCP server.

Input:

```json
{
  "detailLevel": "BASIC"
}
```

Allowed `detailLevel` values are `BASIC` and `EXTENDED`. The value is optional and defaults to `BASIC`.

Output:

```json
{
  "name": "ai-mcp-server",
  "version": "0.0.1",
  "description": "MCP server for analyzing Gradle/Spring Boot project structure.",
  "detailLevel": "BASIC",
  "capabilities": ["mcp-tools", "mcp-resources", "mcp-prompts"],
  "generatedAt": "2026-06-19T00:00:00Z"
}
```

Error cases:

- `detailLevel` is not `BASIC` or `EXTENDED`
- `detailLevel` exceeds 16 characters

### Tool: `analyze_project_structure`

Purpose: analyzes a local project directory for Java package structure, Gradle build
metadata, Java version, Spring Boot version, dependencies, and test structure.

Input:

```json
{
  "projectPath": "D:/workspace/AI-MCP"
}
```

`projectPath` must point to a readable project directory. The analyzer supports
`build.gradle.kts` and `build.gradle`, preferring `build.gradle.kts` when both exist.
The tool performs static analysis only and does not execute Gradle.

Output:

```json
{
  "projectPath": "D:/workspace/AI-MCP",
  "projectName": "ai-mcp",
  "packages": [
    {
      "sourceSet": "main",
      "packageName": "com.hanwha.mcp.bootstrap",
      "sourceFileCount": 4
    }
  ],
  "build": {
    "present": true,
    "fileName": "build.gradle",
    "javaVersion": "21",
    "springBootVersion": "4.0.6",
    "dependencies": [
      {
        "configuration": "implementation",
        "notation": "org.springframework.boot:spring-boot-starter-web"
      }
    ]
  },
  "testStructure": {
    "present": true,
    "directories": ["src/test/java"],
    "testSourceFileCount": 4,
    "testClassCount": 4,
    "frameworks": ["Spring Boot Test", "JUnit 5", "AssertJ"]
  },
  "warnings": []
}
```

Error cases:

- `projectPath` is blank, too long, or contains control characters
- `projectPath` does not exist
- `projectPath` is not a readable directory

### Tools: `write_json_file` and `read_json_file`

Purpose: safely writes arbitrary non-null JSON values to UTF-8 files and reads files
back as parsed JSON. Both tools only accept relative `.json` paths below the configured
`mcp.json-files.root-directory`. Absolute paths, path traversal, and symbolic links are rejected.

Write input:

```json
{
  "relativePath": "samples/customer.json",
  "jsonData": {"id": 100, "name": "Hanwha"},
  "overwrite": false,
  "prettyPrint": true
}
```

`overwrite` defaults to `false`; `prettyPrint` defaults to `true`. Parent directories
are created as needed and the completed JSON is moved into place. Output reports the
relative path, UTF-8 byte size, and whether an existing file was replaced.

Read input and output:

```json
{"relativePath": "samples/customer.json"}
```

```json
{
  "relativePath": "samples/customer.json",
  "jsonData": {"id": 100, "name": "Hanwha"},
  "sizeBytes": 38
}
```

Error cases include blank or non-`.json` paths, paths outside the configured root,
symbolic links, invalid JSON files, duplicate writes without `overwrite`, and content
larger than `mcp.json-files.max-file-size-bytes`.


### Tool: `generate_mybatis_mapper`

Purpose: inspects a configured JDBC database table and generates MyBatis DTO,
mapper interface, and mapper XML artifacts from the table columns and primary key.
The tool returns generated file contents; it does not write files to disk.

Input:

```json
{
  "tableName": "public.users",
  "schemaName": null,
  "domainObjectName": "User",
  "basePackage": "com.example.app",
  "dtoPackage": null,
  "mapperPackage": null,
  "operations": "CRUD"
}
```

`tableName` is required. `schemaName` may be passed separately or as `schema.table`.
`domainObjectName` defaults to the table name in PascalCase. `operations` defaults
to `CRUD` and supports `SELECT`, `SELECT_BY_ID`, `SELECT_ALL`, `INSERT`, `UPDATE`,
`UPDATE_BY_ID`, `DELETE`, and `DELETE_BY_ID`.

Output shape:

```json
{
  "databaseProductName": "PostgreSQL",
  "schemaName": "public",
  "tableName": "users",
  "dtoClassName": "UserDto",
  "mapperInterfaceName": "UserMapper",
  "mapperNamespace": "com.example.app.mapper.UserMapper",
  "columns": [
    {
      "columnName": "id",
      "propertyName": "id",
      "jdbcType": "BIGINT",
      "javaType": "Long",
      "primaryKey": true,
      "autoIncrement": true
    }
  ],
  "files": [
    {
      "role": "dto",
      "suggestedPath": "src/main/java/com/example/app/dto/UserDto.java",
      "language": "java",
      "content": "..."
    }
  ],
  "warnings": []
}
```

Error cases:

- `mcp.mybatis.datasource.url` is not configured
- The configured JDBC driver class is not available
- The requested table cannot be found
- `tableName`, package names, or operation names are invalid


### Database metadata tools

These tools inspect the configured JDBC database without modifying it. `schemaName`
is optional for all table-scoped tools, and table names may be passed as
`schema.table` when `schemaName` is omitted.

- `list_database_tables`: lists tables and views, optionally within one schema.
- `search_database_tables`: searches related tables by keyword across table names,
  schema names, table remarks, column names, column remarks, and column type names.
- `describe_database_table_columns`: returns columns, JDBC type code/name, primary-key
  flag, nullable flag, auto-increment flag, ordinal position, size, default value,
  and remarks.
- `describe_database_foreign_keys`: returns imported and exported FK relationships.
- `describe_database_indexes`: returns index names, indexed columns, uniqueness,
  ordinal position, index type, sort direction, cardinality, pages, and filter condition.
- `describe_database_comments`: returns table remarks and column remarks.

### Source ontology tool

`search_source_ontology` performs read-only searches against the Java source graph
stored in Neo4j. It supports these node types:

- `JAVA_TYPE`: Java classes, interfaces, records, enums, and external types.
- `METHOD`: declared and resolved method nodes.
- `FIELD`: Java fields.
- `API_ENDPOINT`: HTTP method and endpoint path nodes.
- `SQL_STATEMENT`: MyBatis statement identifiers, namespaces, SQL, and operations.

All arguments are optional. `nodeTypes` defaults to all five types, `limit` defaults
to `50`, and the maximum limit is `100`. `query` is matched case-insensitively against
names, FQNs, file paths, signatures, endpoint paths, namespaces, statement IDs, and
SQL. `projectId` is an exact filter.

Example:

```json
{
  "nodeTypes": ["JAVA_TYPE", "METHOD", "API_ENDPOINT"],
  "query": "user",
  "projectId": "management",
  "limit": 25
}
```

The tool never creates, updates, or deletes Neo4j data. Configure a Neo4j account
with read-only privileges for production use. If Neo4j is unavailable, AI-MCP can
still start; only invocations of this tool fail.

### Secure coding tools

The server connects to the configured `secure-coding-mcp` Streamable HTTP endpoint
and re-exposes its Semgrep CE tools through this server's `/mcp` endpoint. Tool
input and output schemas are discovered from the downstream MCP server.

- `scan_project`: scans a Java project below the downstream server's workspace.
- `scan_file`: scans one Java file below the downstream server's workspace.
- `scan_source`: scans UTF-8 Java source content without a shared filesystem.
- `list_rules`: lists the Semgrep rule sets available on the downstream server.

Example `scan_project` arguments:

```yaml
path: my-java-project
ruleSets:
  - java-security
```

`ruleSets` is optional. Paths used by `scan_project` and `scan_file` are resolved by
`secure-coding-mcp`, so those tools still require a mounted source workspace.

Example `scan_source` arguments:

```json
{
  "fileName": "UserService.java",
  "source": "public class UserService {}",
  "ruleSets": ["java-security"]
}
```

`scan_source` forwards the source as an MCP tool argument. AI-MCP does not persist or
log the source. The downstream server creates an isolated temporary file for Semgrep
and deletes it immediately after the scan.

### EasyOCR tools

The server also connects to the configured EasyOCR Streamable HTTP endpoint and
re-exposes its OCR tools through the same AI-MCP `/mcp` endpoint.

- `ocr_image_file`: extracts Korean and English text from an image file visible to
  the EasyOCR server and allowed by its `EASYOCR_ALLOWED_DIRS` setting.
- `ocr_image_base64`: extracts text from a Base64 image or image data URL. Use this
  tool when AI-MCP and EasyOCR do not share a filesystem.

Example Base64 tool arguments:

```json
{
  "image_base64": "data:image/png;base64,..."
}
```

The downstream response contains the combined `text`, detected `regions`, region
count, configured languages, and source. Invalid Base64 data, unsupported image
types, files outside the allowed directories, and images larger than 20 MB are
returned as tool errors.

### PowerPoint generation tools

The server connects to the configured PPT generation Streamable HTTP endpoint and
re-exposes its tools through the same AI-MCP `/mcp` endpoint.
The Python implementation is located at `rag-server/app/ppt` and uses the
`rag-server/.venv-ppt` environment, so it does not share dependencies with OCR or RAG.

- `analyze_ppt_template`: analyzes slide masters, layouts, placeholders, dimensions,
  and source-slide structure for a PPTX visible to the PPT server.
- `generate_presentation`: generates an editable PPTX from content with the selected
  template and returns the output path, digest, requested slide count, and actual
  generated slide count.

Example generation arguments:

```json
{
  "content": "2026년 하반기 기술 전환 계획",
  "template_path": "inbox/company-template.pptx",
  "output_name": "2026-roadmap.pptx",
  "slides": 10,
  "language": "Korean",
  "provider": "openai"
}
```

Start the downstream server before enabling downstream MCP clients:

```powershell
cd rag-server
./start-ppt-server.ps1
```

Template file access is controlled by the PPT server's `PPT_MCP_ALLOWED_DIRS`.

### Playwright browser tools

AI-MCP connects to the Microsoft Playwright MCP server and re-exposes its browser
automation tools through the same AI-MCP `/mcp` endpoint. The downstream server
uses `http://localhost:8003/pwm` by default.

Available tool names are discovered from the downstream server and currently
include navigation, page snapshots, screenshots, form input, mouse/keyboard
interaction, tabs, dialogs, console messages, and network inspection. Clients must
select individual Tool names such as `browser_navigate`, `browser_snapshot`, or
`browser_click` as their operation.

The shared browser profile can contain authenticated sessions. Restrict AI-MCP and
Playwright MCP to trusted local clients, configure allowed/blocked origins, and do
not send credentials through Tool arguments. `browser_run_code_unsafe` executes
arbitrary Playwright code and must not be enabled for untrusted workflows.

Example table lookup input:

```json
{
  "tableName": "public.users",
  "schemaName": null
}
```
### Resource: `server://info`

Purpose: exposes read-only JSON server metadata.

Access pattern:

```text
server://info
```

Example response:

```json
{
  "name": "ai-mcp-server",
  "version": "0.0.1",
  "description": "MCP server for analyzing Gradle/Spring Boot project structure.",
  "detailLevel": "EXTENDED",
  "capabilities": ["mcp-tools", "mcp-resources", "mcp-prompts", "actuator", "metrics"]
}
```

### Prompt: `summarize_server_status`

Intent: asks an AI client to summarize server status using `server://info` as the primary source.

Example usage:

```json
{
  "audience": "operations team"
}
```

## Configuration

Main configuration lives in `src/main/resources/application.yml`.

Important properties:

```yaml
spring.ai.mcp.server.protocol: STREAMABLE
spring.ai.mcp.server.streamable-http.mcp-endpoint: /mcp
spring.ai.mcp.server.expose-mcp-client-tools: true
spring.ai.mcp.client.enabled: ${DOWNSTREAM_MCP_ENABLED:${SECURE_CODING_MCP_ENABLED:false}}
spring.ai.mcp.client.request-timeout: ${DOWNSTREAM_MCP_REQUEST_TIMEOUT:${SECURE_CODING_MCP_REQUEST_TIMEOUT:900s}}
spring.ai.mcp.client.streamable-http.connections.secure-coding-mcp.url: ${SECURE_CODING_MCP_URL:http://localhost:18090}
spring.ai.mcp.client.streamable-http.connections.secure-coding-mcp.endpoint: ${SECURE_CODING_MCP_ENDPOINT:/mcp}
spring.ai.mcp.client.streamable-http.connections.easyocr-mcp.url: ${EASYOCR_MCP_URL:http://localhost:8001}
spring.ai.mcp.client.streamable-http.connections.easyocr-mcp.endpoint: ${EASYOCR_MCP_ENDPOINT:/ocr}
spring.ai.mcp.client.streamable-http.connections.ppt-mcp.url: ${PPT_MCP_URL:http://localhost:8002}
spring.ai.mcp.client.streamable-http.connections.ppt-mcp.endpoint: ${PPT_MCP_ENDPOINT:/ppt}
spring.ai.mcp.client.streamable-http.connections.playwright-mcp.url: ${PLAYWRIGHT_MCP_URL:http://localhost:8003}
spring.ai.mcp.client.streamable-http.connections.playwright-mcp.endpoint: ${PLAYWRIGHT_MCP_ENDPOINT:/pwm}
mcp.server.metadata.name: ai-mcp-server
mcp.server.metadata.version: 0.0.1
mcp.server.metadata.description: MCP server for analyzing Java projects, querying source ontology, and generating MyBatis artifacts.
mcp.ontology.neo4j.uri: ${NEO4J_URI:bolt://localhost:7687}
mcp.ontology.neo4j.username: ${NEO4J_USERNAME:neo4j}
mcp.ontology.neo4j.password: ${NEO4J_PASSWORD:}
mcp.ontology.neo4j.database: ${NEO4J_DATABASE:neo4j}
mcp.mybatis.datasource.url: ${MCP_MYBATIS_DB_URL:}
mcp.mybatis.datasource.username: ${MCP_MYBATIS_DB_USERNAME:}
mcp.mybatis.datasource.password: ${MCP_MYBATIS_DB_PASSWORD:}
mcp.mybatis.datasource.driver-class-name: ${MCP_MYBATIS_DB_DRIVER:org.postgresql.Driver}
mcp.mybatis.generator.base-package: ${MCP_MYBATIS_BASE_PACKAGE:com.example.app}
mcp.mybatis.generator.default-schema: ${MCP_MYBATIS_DEFAULT_SCHEMA:}
mcp.llm.provider: ${LLM_PROVIDER:gemini}
mcp.llm.fallback-enabled: ${LLM_FALLBACK_ENABLED:false}
mcp.llm.fallback-provider: ${LLM_FALLBACK_PROVIDER:openai}
mcp.llm.openai.api-key: ${OPENAI_API_KEY:}
mcp.llm.openai.model: ${OPENAI_MODEL:gpt-5}
mcp.llm.openai.base-url: ${OPENAI_BASE_URL:https://api.openai.com/v1}
mcp.llm.gemini.api-key: ${GEMINI_API_KEY:}
mcp.llm.gemini.model: ${GEMINI_MODEL:gemini-2.5-flash}
mcp.llm.gemini.base-url: ${GEMINI_BASE_URL:https://generativelanguage.googleapis.com}
mcp.rag.search-url: ${RAG_SEARCH_URL:http://127.0.0.1:8000/api/search}
mcp.json-files.root-directory: ${MCP_JSON_FILE_ROOT:./data/json-files}
mcp.json-files.max-file-size-bytes: ${MCP_JSON_FILE_MAX_BYTES:1048576}
```

Downstream MCP clients are disabled by default so the AI-MCP server can start without contacting local or external MCP services. Set `DOWNSTREAM_MCP_ENABLED=true` only when every configured downstream MCP connection is reachable. The legacy `SECURE_CODING_MCP_ENABLED=true` flag remains supported as an explicit opt-in.

Actuator exposes `health`, `info`, and `metrics`.

When this application runs directly on the host, the default downstream URL uses
the published Docker port `http://localhost:18090`. When both applications run in
the same Docker Compose network, configure the AI MCP service with:

```yaml
environment:
  SECURE_CODING_MCP_URL: http://secure-coding-mcp:8080
```

The downstream MCP client is disabled by default. When enabled, SecureCoding MCP,
EasyOCR MCP, PPT MCP, and Playwright MCP must all be reachable while AI-MCP starts. Set
`DOWNSTREAM_MCP_ENABLED=true` only after the configured downstream services are
running. `SECURE_CODING_MCP_ENABLED` remains a backward-compatible fallback for
the global client switch.

`DOWNSTREAM_MCP_REQUEST_TIMEOUT` defaults to `900s`; the legacy
`SECURE_CODING_MCP_REQUEST_TIMEOUT` remains a fallback. `EASYOCR_MCP_URL` defaults
to `http://localhost:8001` with endpoint `/ocr`. `PPT_MCP_URL` defaults to
`http://localhost:8002` with endpoint `/ppt`. `PLAYWRIGHT_MCP_URL` defaults to
`http://localhost:8003` with endpoint `/pwm`.

## Build and Test

```bash
./gradlew clean test
```

On Windows:

```powershell
$env:JAVA_OPTS='-Djavax.net.ssl.trustStoreType=WINDOWS-ROOT'
.\gradlew.bat clean test
.\gradlew.bat ragTest
.\gradlew.bat pptTest
.\gradlew.bat pythonServicesTest
```

To verify the `legacy-interface` MCP server running in Docker, start the container
and run the dedicated integration-test task:

```powershell
.\gradlew.bat legacyInterfaceMcpTest
```

The test initializes a Streamable HTTP MCP session, verifies `scan_project`, `scan_file`, `scan_source`, and `list_rules` are exposed,
then invokes both `scan_source` and the read-only `list_rules` tool. The default endpoint is `http://localhost:18090/mcp`. Override it when needed:

```powershell
$env:LEGACY_INTERFACE_MCP_URL='http://localhost:18090/mcp'
.\gradlew.bat legacyInterfaceMcpTest
```

The regular `test` task excludes this Docker-dependent integration test.

If VS Code reports a Spring IO certificate error such as `PKIX path building failed`
while fetching Spring project metadata, reload the VS Code window after opening this
workspace. The workspace config in `.vscode/settings.json` passes
`-Djavax.net.ssl.trustStoreType=WINDOWS-ROOT` to the Java and Spring Boot language
servers so they can use the Windows trusted root certificate store.

## Run

```bash
./gradlew bootRun
```

The MCP streamable HTTP endpoint is available at `/mcp`.

### Operational diagnostics

`diagnose_operational_snapshot(snapshot_json)` analyzes up to 100 sanitized workflow, batch project, batch task, and Batch Agent outcome events supplied by the caller. It returns status, failure count, coverage, and event findings without calling an LLM or reading operational databases or raw logs. The result is evidence about the supplied snapshot only; the caller must authenticate and scope its source data. AI-WORKFLOW supplies a tenant-scoped snapshot of its most recent 24 hours of persisted outcomes through its AI chat route.
