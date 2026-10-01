param(
    [string]$HostAddress = "127.0.0.1",
    [ValidateRange(1, 65535)]
    [int]$Port = 8003,
    [ValidateSet("chrome", "firefox", "webkit", "msedge")]
    [string]$Browser = "chrome",
    [string]$UserDataDirectory = "",
    [string]$StorageState = "",
    [string]$AllowedOrigins = "",
    [string]$BlockedOrigins = "",
    [switch]$Headless,
    [switch]$Isolated,
    [switch]$Restart,
    [switch]$SkipInstall
)

$ErrorActionPreference = "Stop"

$ScriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RuntimeDirectory = Join-Path $ScriptDir "playwright-mcp"
$PackageJson = Join-Path $RuntimeDirectory "package.json"
$PackageLock = Join-Path $RuntimeDirectory "package-lock.json"
$McpExecutable = Join-Path $RuntimeDirectory "node_modules/.bin/playwright-mcp.cmd"
Set-Location $ScriptDir

if ($Restart) {
    Write-Host "Stopping Playwright MCP server processes using port $Port..."
    $Connections = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue
    $ProcessIds = $Connections |
        Select-Object -ExpandProperty OwningProcess -Unique |
        Where-Object { $_ -and $_ -ne $PID }

    if ($ProcessIds) {
        foreach ($ProcessId in $ProcessIds) {
            $Process = Get-Process -Id $ProcessId -ErrorAction SilentlyContinue
            if ($Process) {
                Write-Host "Stopping process $($Process.ProcessName) ($ProcessId)"
                Stop-Process -Id $ProcessId -Force
            }
        }
        Start-Sleep -Seconds 2
    } else {
        Write-Host "No running Playwright MCP server process found on port $Port."
    }
}

if (-not (Test-Path -LiteralPath $PackageJson)) {
    throw "Playwright MCP package manifest not found: $PackageJson"
}

if (-not $SkipInstall) {
    Write-Host "Installing Playwright MCP dependencies in $RuntimeDirectory..."
    if (Test-Path -LiteralPath $PackageLock) {
        & npm ci --prefix $RuntimeDirectory
    } else {
        & npm install --prefix $RuntimeDirectory
    }
    if ($LASTEXITCODE -ne 0) {
        throw "Playwright MCP dependency installation failed with exit code $LASTEXITCODE."
    }
}

if (-not (Test-Path -LiteralPath $McpExecutable)) {
    throw "Playwright MCP is not installed. Run this script without -SkipInstall first."
}

$OutputDirectory = Join-Path $ScriptDir "data/playwright-output"
if (-not (Test-Path -LiteralPath $OutputDirectory)) {
    New-Item -ItemType Directory -Path $OutputDirectory -Force | Out-Null
}

$Arguments = @(
    "--host", $HostAddress,
    "--port", [string]$Port,
    "--browser", $Browser,
    "--output-dir", $OutputDirectory,
    "--shared-browser-context"
)

if ($Headless) {
    $Arguments += "--headless"
}
if ($Isolated) {
    $Arguments += "--isolated"
    if ($StorageState) {
        $ResolvedStorageState = [System.IO.Path]::GetFullPath($StorageState)
        if (-not (Test-Path -LiteralPath $ResolvedStorageState)) {
            throw "Storage state file not found: $ResolvedStorageState"
        }
        $Arguments += @("--storage-state", $ResolvedStorageState)
    }
} else {
    if ($StorageState) {
        throw "-StorageState requires -Isolated. Use -UserDataDirectory for a persistent login session."
    }
    $ResolvedUserDataDirectory = if ($UserDataDirectory) {
        [System.IO.Path]::GetFullPath($UserDataDirectory)
    } else {
        Join-Path $ScriptDir "data/playwright-profile"
    }
    if (-not (Test-Path -LiteralPath $ResolvedUserDataDirectory)) {
        New-Item -ItemType Directory -Path $ResolvedUserDataDirectory -Force | Out-Null
    }
    $Arguments += @("--user-data-dir", $ResolvedUserDataDirectory)
}
if ($AllowedOrigins) {
    $Arguments += @("--allowed-origins", $AllowedOrigins)
}
if ($BlockedOrigins) {
    $Arguments += @("--blocked-origins", $BlockedOrigins)
}

$Action = if ($Restart) { "Restarting" } else { "Starting" }
Write-Host ("{0} Playwright MCP server at http://localhost:{1}/pwm" -f $Action, $Port)
Write-Host "Browser: $Browser"
Write-Host "Headless: $($Headless.IsPresent)"
Write-Host "Isolated session: $($Isolated.IsPresent)"
Write-Host "Output directory: $OutputDirectory"

& $McpExecutable @Arguments
if ($LASTEXITCODE -ne 0) {
    throw "Playwright MCP server exited with code $LASTEXITCODE."
}
