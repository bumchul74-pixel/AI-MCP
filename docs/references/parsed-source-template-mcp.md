# Parsed source template lookup MCP

`search_parsed_source_templates` finds templates in the AI-WORKFLOW PostgreSQL
`source_template_bundle` and `source_template_file` tables. Results include file
IDs, paths, parser kinds, package names, and `symbolsJson`, but not source text.
Use `get_parsed_source_template` with an exact file ID to retrieve the full
`content_template` (at most 256 KiB).

Both tools are read-only and accept a required `projectId`. Search supports
`CONTROLLER`, `SERVICE`, `MAPPER` (Java and XML), `MAPPER_JAVA`, `MAPPER_XML`,
`DTO`, `DOMAIN`, and `ALL`. Only files with `parse_status = PARSED` are returned;
variable templates and non-parsed files are deliberately excluded. Search is
limited to 20 results. Database queries use bound parameters and the configured
tenant, never a tenant value supplied by the model.

Configure the AI-WORKFLOW database connection independently of the existing
MyBatis metadata database:

- `MCP_SOURCE_TEMPLATE_DB_URL` (JDBC PostgreSQL URL)
- `MCP_SOURCE_TEMPLATE_DB_USERNAME`
- `MCP_SOURCE_TEMPLATE_DB_PASSWORD`
- `MCP_SOURCE_TEMPLATE_TENANT`

Use a database user with `SELECT` on only these two tables. Without this
configuration the tools fail closed. The MCP endpoint must be restricted to
trusted callers: the supplied `projectId` is a filter, not proof of the user's
authorization. Before exposing this through the AI chat to multiple users,
the gateway must authenticate the caller and enforce project-level access.

These tools retrieve source-generation references; they do not query drawing
data, generate code, or persist generated artifacts.
