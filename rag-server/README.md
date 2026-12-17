# Local RAG and MCP Servers

Spring Boot backend expects this server at `http://localhost:8000`.

## Start All Servers

Start RAG, EasyOCR MCP, PPT MCP, Playwright MCP, and both Docling MCP processes sequentially with one command:

```powershell
cd D:/workspace/AI-MCP/rag-server
./start-all-servers.ps1
```

By default, the integrated launcher reuses the existing virtual environments and does
not run dependency installation again. Install or update the Python and Node.js
dependencies explicitly with:

```powershell
./start-all-servers.ps1 -InstallDependencies
```

If the isolated Docling runtime does not exist yet, it is bootstrapped automatically
even in the default reuse mode. The first installation downloads local document and
OCR dependencies, so the integrated readiness timeout defaults to 20 minutes.

The script starts RAG first and waits for port `8000`, then starts EasyOCR on
`8001`, PPT MCP on `8002`, Playwright MCP on `8003`, and Docling MCP on `8004`.
The Docling runtime selects OCR per PDF page after checking extractable text.
A service whose port is already
listening is reported as `ALREADY RUNNING` and is not duplicated. Each server
runs in the background and writes startup logs under `logs/server-start`.

Useful options:

```powershell
./start-all-servers.ps1 -Restart
./start-all-servers.ps1 -Restart -InstallDependencies
./start-all-servers.ps1 -RagNoReload
./start-all-servers.ps1 -PptOffline
./start-all-servers.ps1 -PlaywrightHeadless
./start-all-servers.ps1 -PlaywrightBrowser msedge
./start-all-servers.ps1 -DoclingConversionMode local
./start-all-servers.ps1 -DoclingConversionMode remote -DoclingServiceUrl "https://docling.example.com"
./start-all-servers.ps1 -ReadyTimeoutSeconds 900
```

`-SkipInstall` is still accepted for compatibility, but it is now the default behavior.

## Run

```powershell
cd D:/workspace/AI-MCP/rag-server
.\start-rag-server.ps1
```

The script creates `.venv` if needed, installs dependencies, creates the
`inbox` directory, and starts FastAPI on port `8000`.

Optional arguments:

```powershell
.\start-rag-server.ps1 -Port 8000
.\start-rag-server.ps1 -HostAddress 127.0.0.1 -Port 8000
.\start-rag-server.ps1 -Restart
.\start-rag-server.ps1 -NoReload
.\start-rag-server.ps1 -SkipInstall
```

## Restart

```powershell
cd D:/workspace/AI-MCP/rag-server
.\start-rag-server.ps1 -Restart
```

The `-Restart` option stops the process listening on port `8000`, then starts
the RAG server again.

Optional arguments:

```powershell
.\start-rag-server.ps1 -Restart -Port 8000
.\start-rag-server.ps1 -Restart -HostAddress 127.0.0.1 -Port 8000
.\start-rag-server.ps1 -Restart -NoReload
.\start-rag-server.ps1 -Restart -SkipInstall
```

Manual run:

```powershell
cd D:/workspace/AI-MCP/rag-server
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
```

## Index Documents

```powershell
python scripts/index_directory.py --path ..\src\main\java --source backend-source
```

## Watch And Index Files

The RAG server can poll a drop directory, index supported files, and delete each
file after successful indexing.

Default watch directory:

```text
rag-server/inbox
```

Run with defaults:

```powershell
cd rag-server
.\.venv\Scripts\Activate.ps1
uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
```

Put Java files or folders containing Java files into `rag-server/inbox`.
The server checks the directory every 30 seconds, recursively indexes ready
files, and deletes each indexed file after successful indexing. Empty folders
are removed after their files are indexed.

Example:

```text
rag-server/inbox\standard-source\UserController.java
rag-server/inbox\standard-source\service\UserService.java
```

Do not put source folders directly under `rag-server`; put them under
`rag-server/inbox`.

Configuration in `src\main\resources\application.yml`:

```yaml
rag:
  watch:
    enabled: ${RAG_WATCH_ENABLED:true}
    directory: ${RAG_WATCH_DIR:rag-server/inbox}
    interval-seconds: ${RAG_WATCH_INTERVAL_SECONDS:30}
    source: ${RAG_WATCH_SOURCE:backend-source}
    chunk-size: ${RAG_CHUNK_SIZE:1200}
    overlap: ${RAG_CHUNK_OVERLAP:150}
    min-file-age-seconds: ${RAG_WATCH_MIN_FILE_AGE_SECONDS:2}
```

Environment variables override `application.yml`:

```powershell
$env:RAG_WATCH_ENABLED="true"
$env:RAG_WATCH_DIR="D:/workspace/AI-MCP/rag-server/inbox"
$env:RAG_WATCH_INTERVAL_SECONDS="30"
$env:RAG_WATCH_SOURCE="backend-source"
$env:RAG_CHUNK_SIZE="1200"
$env:RAG_CHUNK_OVERLAP="150"
```

Do not point `RAG_WATCH_DIR` at `src\main\java` unless deleting those source
files after indexing is intentional.

## EasyOCR MCP Server

EasyOCR MCP runs as a separate process and shares the rag-server virtual
environment. Korean and English are enabled by default, and model files are
stored under data/easyocr-models.

Install OCR dependencies:

    ./.venv/Scripts/python.exe -m pip install -r requirements-ocr-mcp.txt

Run with the default stdio transport:

    ./.venv/Scripts/python.exe -m app.ocr.easyocr_server

Run with streamable HTTP on port 8001 using the start script:

    ./start-easyocr-server.ps1

Restart the server or skip dependency installation:

    ./start-easyocr-server.ps1 -Restart
    ./start-easyocr-server.ps1 -SkipInstall

Optional arguments:

    ./start-easyocr-server.ps1 -HostAddress 127.0.0.1 -Port 8001
    ./start-easyocr-server.ps1 -Languages "ko,en"
    ./start-easyocr-server.ps1 -Gpu
    ./start-easyocr-server.ps1 -ModelDirectory "D:/models/easyocr"
    ./start-easyocr-server.ps1 -AllowedDirectories "D:/images;D:/uploads"

Available tools:

- ocr_image_file: reads an image under rag-server/inbox or project uploads
- ocr_image_base64: reads Base64 image data or an image data URL
- ocr_document_base64: reads a Base64 PDF or image; PDFs are rendered and
  processed page by page

The Spring Boot application connects directly to this server at
`http://localhost:8001/ocr`. Override it with `EASYOCR_MCP_BASE_URL` and
`EASYOCR_MCP_ENDPOINT`. AI chat OCR accepts PDF and common image formats,
with a default limit of 20 MB and 10 PDF pages.

Configuration environment variables:

    $env:EASYOCR_LANGUAGES="ko,en"
    $env:EASYOCR_GPU="false"
    $env:EASYOCR_MODEL_DIR="D:/workspace/AI-MCP/rag-server/data/easyocr-models"
    $env:EASYOCR_ALLOWED_DIRS="D:/images;D:/workspace/AI-MCP/uploads"

## PowerPoint MCP Server

The PPT MCP server runs as a separate Streamable HTTP process on
`http://127.0.0.1:8002/ppt`. Its Python package is under `app/ppt` and it uses
the dedicated `.venv-ppt` environment so AutoPPT dependencies remain isolated
from RAG and EasyOCR.

Start or restart it from this directory:

```powershell
./start-ppt-server.ps1
./start-ppt-server.ps1 -Restart
```

See [PPT-SERVER.md](PPT-SERVER.md) for provider settings, file access rules,
available MCP tools, and offline generation.

## Playwright MCP Server

The official Microsoft Playwright MCP server is installed in the isolated
`playwright-mcp/node_modules` runtime and runs as a Streamable HTTP service at
`http://localhost:8003/pwm`. Its persistent browser profile is stored under
`data/playwright-profile`, so login cookies can survive server restarts.
Node.js 20 or newer is required.

The Playwright MCP context path is `/pwm`.

Install dependencies and start it:

```powershell
./start-playwright-server.ps1
```

Start it without reinstalling dependencies, restart it, or run without a visible
browser window:

```powershell
./start-playwright-server.ps1 -SkipInstall
./start-playwright-server.ps1 -Restart -SkipInstall
./start-playwright-server.ps1 -Headless -SkipInstall
./start-playwright-server.ps1 -Browser msedge -SkipInstall
```

For an ephemeral session, use `-Isolated`. A previously exported Playwright
storage-state file can be loaded only with isolated mode:

```powershell
./start-playwright-server.ps1 -Isolated -StorageState "D:/secrets/storage-state.json"
```

Limit browser requests when the target sites are known:

```powershell
./start-playwright-server.ps1 -AllowedOrigins "https://example.com;https://login.example.com"
```

Do not commit passwords, `.env` files, storage-state files, or browser profiles.
Use the Playwright MCP `--secrets` mechanism or a secret manager when credentials
must be supplied non-interactively.

## Docling MCP Server

The official Docling MCP server is configured as an isolated Python project under
`docling-mcp`. It uses its own `docling-mcp/.venv` and runs as a Streamable HTTP
service at `http://127.0.0.1:8004/dcg` with Streamable HTTP JSON responses.
For local PDFs, it checks text on each page and selects OCR only when needed.

Local document conversion is enabled by default:

```powershell
./start-docling-server.ps1
./start-docling-server.ps1 -Restart -SkipInstall
```

The first command installs the pinned `docling-mcp[local]` dependency. Initial
installation and the first local conversion can take longer because document and
OCR model dependencies are downloaded.

For a separately deployed Docling Serve API, copy `docling-mcp/.env.example` to
`docling-mcp/.env`, configure the API key, and start in remote mode:

```powershell
./start-docling-server.ps1 -ConversionMode remote -ServiceUrl "https://docling.example.com"
```

AI-MCP connects to `http://localhost:8004/dcg` by default. Override the downstream
connection with `DOCLING_MCP_URL` and `DOCLING_MCP_ENDPOINT`.

## Search API

```http
POST /api/search
Content-Type: application/json

{
  "query": "User controller structure"
}
```
