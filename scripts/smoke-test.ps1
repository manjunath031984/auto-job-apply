# Smoke-test Spring Actuator health endpoints (Windows / PowerShell).
# Usage:
#   .\scripts\smoke-test.ps1
#   .\scripts\smoke-test.ps1 -BaseUrl http://localhost:8080 -TimeoutSeconds 120

[CmdletBinding()]
param(
    [string]$BaseUrl = $(if ($env:BASE_URL) { $env:BASE_URL } else { "http://localhost:8080" }),
    [int]$TimeoutSeconds = $(if ($env:TIMEOUT_SECONDS) { [int]$env:TIMEOUT_SECONDS } else { 90 }),
    [int]$IntervalSeconds = 3
)

$ErrorActionPreference = "Stop"

$endpoints = @(
    "/actuator/health",
    "/actuator/health/liveness",
    "/actuator/health/readiness"
)

function Test-Endpoint([string]$Url) {
    try {
        $response = Invoke-WebRequest -Uri $Url -UseBasicParsing -TimeoutSec 5
        return $response.StatusCode -ge 200 -and $response.StatusCode -lt 300
    }
    catch {
        return $false
    }
}

Write-Host "Waiting for readiness at $BaseUrl (timeout ${TimeoutSeconds}s)..."
$elapsed = 0
while ($elapsed -lt $TimeoutSeconds) {
    if (Test-Endpoint "$BaseUrl/actuator/health/readiness") {
        Write-Host "Readiness OK"
        break
    }
    Start-Sleep -Seconds $IntervalSeconds
    $elapsed += $IntervalSeconds
}

if ($elapsed -ge $TimeoutSeconds) {
    Write-Error "Readiness not healthy within ${TimeoutSeconds}s"
    exit 1
}

$failed = $false
foreach ($path in $endpoints) {
    $url = "$BaseUrl$path"
    Write-Host "GET $url"
    if (Test-Endpoint $url) {
        Write-Host "  OK $path"
    }
    else {
        Write-Host "  FAIL $path" -ForegroundColor Red
        $failed = $true
    }
}

if ($failed) {
    Write-Error "Smoke tests failed"
    exit 1
}

Write-Host "Smoke tests passed"
exit 0
