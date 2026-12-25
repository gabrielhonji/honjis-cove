param([Parameter(ValueFromRemainingArguments=$true)][string[]]$AppArguments)
$ErrorActionPreference = 'Stop'
try {
    if (Test-Path -LiteralPath (Join-Path $PSScriptRoot 'honji-portable.mode')) {
        $env:HONJI_DATA_DIR = Join-Path $PSScriptRoot 'dados-portateis\data'
        $env:HONJI_CONFIG_FILE = Join-Path $PSScriptRoot 'dados-portateis\tmdb.env'
    }
    $stableData = $env:HONJI_DATA_DIR
    if (!$stableData) { $stableData = Join-Path $env:LOCALAPPDATA 'HONJI-Cove\data' }
    # Capture the real LocalAppData before assigning candidate-only paths.
    $config = $env:HONJI_CONFIG_FILE
    if (!$config) { $config = Join-Path $env:LOCALAPPDATA 'HONJI-Cove\tmdb.env' }
    if (!(Test-Path -LiteralPath $config)) {
        New-Item -ItemType Directory -Path (Split-Path $config) -Force | Out-Null
        [IO.File]::WriteAllText($config, "# Sua chave TMDB pessoal fica somente neste arquivo local.`r`nTMDB_API_KEY=`r`n")
    }
    $configured = [IO.File]::ReadAllLines($config) | Where-Object { $_ -match '^\s*TMDB_API_KEY\s*=\s*[a-fA-F0-9]{32}\s*$' }
    $check = $AppArguments -contains '--honji-check-config'
    $env:COVE_ENV_FILE = $config
    $env:TMDB_API_KEY = $null
    $env:COVE_BACKEND_MODE = 'kotlin'
    $env:COVE_API_BASE = $null
    $env:COVE_DATA_DIR = Join-Path $PSScriptRoot 'honji-data'
    # Use the continuity store only once explicitly prepared and validated.
    $env:HONJI_DATA_DIR = $null
    if (Test-Path -LiteralPath (Join-Path $stableData 'cove.db')) {
        $env:HONJI_DATA_DIR = $stableData
        $env:COVE_DATA_DIR = $stableData
    }
    $env:COVE_MPV_LIBRARY_DIR = $PSScriptRoot
    $env:APPDATA = Join-Path $PSScriptRoot 'honji-home\AppData\Roaming'
    $env:LOCALAPPDATA = Join-Path $PSScriptRoot 'honji-home\AppData\Local'
    $env:USERPROFILE = Join-Path $PSScriptRoot 'honji-home'
    $env:TEMP = Join-Path $PSScriptRoot 'honji-tmp'
    $env:TMP = $env:TEMP
    $env:XDG_RUNTIME_DIR = $env:TEMP
    $env:JAVA_TOOL_OPTIONS = $null
    if ($check) {
        # Native launcher waits for its JVM child; do not delete config on return
        # from an un-awaited parent. Redirect only the secret-free check output.
        $out = Join-Path $env:TEMP 'configuration-check.txt'
        $err = Join-Path $env:TEMP 'configuration-check-error.txt'
        $process = Start-Process (Join-Path $PSScriptRoot 'Cove.exe') -ArgumentList '--honji-check-config' -Wait -PassThru -WindowStyle Hidden -RedirectStandardOutput $out -RedirectStandardError $err
        Get-Content -LiteralPath $out
        Get-Content -LiteralPath $err
        exit $process.ExitCode
    }
    Start-Process (Join-Path $PSScriptRoot 'Cove.exe') -WorkingDirectory $PSScriptRoot -Wait
} catch {
    Write-Host 'Falha na inicializacao. Confira o arquivo de configuracao e permissoes locais; nenhum segredo sera exibido.'
    exit 3
}
