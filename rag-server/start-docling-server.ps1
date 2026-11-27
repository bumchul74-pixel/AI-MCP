param(
    [string]$HostAddress = "127.0.0.1",
    [ValidateRange(1, 65535)]
    [int]$Port = 8004,
    [ValidatePattern("^/[A-Za-z0-9._~!$&'()*+,;=:@%-]+$")]
    [string]$Endpoint = "/dcg",
    [ValidateSet("local", "remote")]
    [string]$ConversionMode = "local",
    [string]$ServiceUrl = "",
    [switch]$Restart,
    [switch]$SkipInstall
)

$ErrorActionPreference = "Stop"

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RuntimeDirectory = Join-Path $ScriptDir "docling-mcp"
$ProjectFile = Join-Path $RuntimeDirectory "pyproject.toml"
$VenvPython = Join-Path $RuntimeDirectory ".venv/Scripts/python.exe"
$ServerExecutable = Join-Path $RuntimeDirectory ".venv/Scripts/ai-mcp-docling-server.exe"
Set-Location $RuntimeDirectory

if ($Restart) {
    Write-Host "Stopping Docling MCP server processes using port $Port..."
    $Connections = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
    $ProcessIds = $Connections |
        Select-Object -ExpandProperty OwningProcess -Unique |
        Where-Object { $_ -and $_ -ne $PID }

    foreach ($ProcessId in $ProcessIds) {
        $Process = Get-Process -Id $ProcessId -ErrorAction SilentlyContinue
        if ($Process) {
            Write-Host "Stopping process $($Process.ProcessName) ($ProcessId)"
            Stop-Process -Id $ProcessId -Force
        }
    }
    if ($ProcessIds) {
        Start-Sleep -Seconds 2
    }
}

if (-not (Test-Path -LiteralPath $ProjectFile)) {
    throw "Docling MCP project manifest not found: $ProjectFile"
}

$NeedsBootstrap = -not (Test-Path -LiteralPath $ServerExecutable)

if (-not (Test-Path -LiteralPath $VenvPython)) {
    Write-Host "Creating isolated Docling MCP Python environment..."
    python -m venv (Join-Path $RuntimeDirectory ".venv")
    if ($LASTEXITCODE -ne 0) {
        throw "Docling MCP virtual environment creation failed with exit code $LASTEXITCODE."
    }
}

if ($NeedsBootstrap -and $SkipInstall) {
    Write-Host "Docling MCP is not installed yet; performing the required first-time installation."
}

if (-not $SkipInstall -or $NeedsBootstrap) {
    Write-Host "Installing Docling MCP dependencies in $RuntimeDirectory..."
    & $VenvPython -m pip install --disable-pip-version-check $RuntimeDirectory
    if ($LASTEXITCODE -ne 0) {
        throw "Docling MCP dependency installation failed with exit code $LASTEXITCODE."
    }
}

if (-not (Test-Path -LiteralPath $ServerExecutable)) {
    throw "Docling MCP installation completed without creating the server executable: $ServerExecutable"
}

$env:DOCLING_MCP_CONVERSION_MODE = $ConversionMode
if ($ServiceUrl) {
    $env:DOCLING_MCP_SERVICE_URL = $ServiceUrl
}

$Action = if ($Restart) { "Restarting" } else { "Starting" }
Write-Host ("{0} Docling MCP server at http://{1}:{2}{3}" -f $Action, $HostAddress, $Port, $Endpoint)
Write-Host "Conversion mode: $ConversionMode"
if ($ConversionMode -eq "remote") {
    Write-Host "Remote service: $($env:DOCLING_MCP_SERVICE_URL)"
}

& $ServerExecutable --host $HostAddress --port $Port --endpoint $Endpoint
if ($LASTEXITCODE -ne 0) {
    throw "Docling MCP server exited with code $LASTEXITCODE."
}
