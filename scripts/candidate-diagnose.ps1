param([Parameter(ValueFromRemainingArguments=$true)][string[]]$AppArguments)
$ErrorActionPreference = 'Stop'

function Select-HonjiStartupTiming {
    param([string[]]$Lines)
    $pattern = '^COVE_STARTUP stage=(provider|torrent_open_ready|torrent_file_ready|torrent_first_chunk_written) (slot=\d+ elapsed_ms=\d+ results=\d+|attempt=\d+ elapsed_ms=\d+ bytes=\d+)$'
    $Lines | Where-Object { $_ -match $pattern }
}

# Dot-sourcing only loads the pure filter, for verification without opening apps.
if ($MyInvocation.InvocationName -eq '.') { return }
$started = [DateTime]::UtcNow
$env:HONJI_STARTUP_TIMING = '1'
& (Join-Path $PSScriptRoot 'candidate-launch.ps1') @AppArguments
$log = Join-Path $PSScriptRoot 'honji-data\logs\cove.log'
if ((Test-Path -LiteralPath $log) -and (Get-Item -LiteralPath $log).LastWriteTimeUtc -ge $started) {
    $lines = @(Select-HonjiStartupTiming -Lines ([IO.File]::ReadAllLines($log)))
    $report = Join-Path $PSScriptRoot 'DIAGNOSTICO-INICIO.txt'
    $lines | Set-Content -LiteralPath $report -Encoding UTF8
    Write-Host "Diagnostico: $report ($($lines.Count) etapas). Nao mede o primeiro quadro nem garante velocidade."
}
