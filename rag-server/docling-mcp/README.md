# Docling MCP Runtime

This directory is an isolated Python project for the official
[`docling-mcp`](https://github.com/docling-project/docling-mcp) server.

The parent `start-docling-server.ps1` script creates `.venv`, installs this
project, and starts a Streamable HTTP endpoint at `http://127.0.0.1:8004/dcg`.
Local conversion is the default, so document conversion runs without a separate
Docling Serve deployment.

```powershell
cd D:/workspace/AI-MCP/rag-server
./start-docling-server.ps1
./start-docling-server.ps1 -Restart -SkipInstall
```

For remote conversion, copy `.env.example` to `.env`, configure the service URL
and API key, then run:

```powershell
./start-docling-server.ps1 -ConversionMode remote
```

Do not commit `.env`, converted source documents, credentials, or model caches.
# Drawing picture export

The `convert_document_into_docling_document` tool accepts `capture_pictures=true` for local PDFs. It retains rendered page and picture crops in the cached Docling document. `list_docling_document_pictures(document_key)` returns at most 20 detected picture indexes with page numbers and PDF bounding boxes; `export_docling_document_picture(document_key, index)` returns one bounded PNG as Base64 with its dimensions and position. Missing cache entries, invalid indexes and images exceeding the size limit fail with a safe validation error. For example, convert a one-page PDF with `capture_pictures=true`, list its pictures using the returned `document_key`, then export index `0` if present. The client must store the PNG separately from Markdown and enforce its own tenant, document and file limits. These tools do not export page screenshots or tables.

## Source PDF row alignment

The layout Markdown export also joins short unnumbered labels, such as `Length p.p.`, to a colon-prefixed value when both occupy one physical PDF row and each has one unique match in the Markdown. Ambiguous rows and rows with multiple value candidates remain unchanged.

`export_docling_document_to_layout_markdown(document_key, max_size)` returns Markdown with detached label, middle, and value fragments joined only when their Docling bounding boxes identify one physical PDF row. Text that appears more than once or lacks reliable page coordinates is left unchanged. The document must remain in the local cache; the result has the same `document_key` and `markdown` fields as the standard export.
