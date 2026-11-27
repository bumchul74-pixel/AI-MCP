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
