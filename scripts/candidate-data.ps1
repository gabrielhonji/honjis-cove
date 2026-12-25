param([ValidateSet('Backup','Export')][string]$Action = 'Backup')
$ErrorActionPreference = 'Stop'
try {
    $portable = Test-Path -LiteralPath (Join-Path $PSScriptRoot 'honji-portable.mode')
    $stable = $env:HONJI_DATA_DIR
    if ($portable) { $stable = Join-Path $PSScriptRoot 'dados-portateis\data' }
    if (!$stable) { $stable = Join-Path $env:LOCALAPPDATA 'HONJI-Cove\data' }
    $data = if ($portable -or (Test-Path -LiteralPath (Join-Path $stable 'cove.db'))) { $stable } else { Join-Path $PSScriptRoot 'honji-data' }
    $database = Join-Path $data 'cove.db'
    if (!(Test-Path -LiteralPath $database)) { throw 'Banco ainda nao foi criado.' }
    $privateRoot = Join-Path $env:LOCALAPPDATA 'HONJI-Cove'
    if ($portable) { $privateRoot = Join-Path $PSScriptRoot 'dados-portateis' }
    $stamp = (Get-Date -Format 'yyyyMMdd-HHmmss') + '-' + [guid]::NewGuid().ToString('N').Substring(0,8)
    if ($Action -eq 'Backup') {
        $output = Join-Path $privateRoot ('backups\manual-' + $stamp + '.db')
        $arguments = @('--backup-data', ('"' + $database + '"'), ('"' + $output + '"'))
    } else {
        $parent = Join-Path $privateRoot 'exports'
        New-Item -ItemType Directory -Path $parent -Force | Out-Null
        $output = Join-Path $parent ('letterboxd-' + $stamp)
        $arguments = @('--letterboxd-export-active', ('"' + $database + '"'), ('"' + $output + '"'))
    }
    $process = Start-Process -FilePath (Join-Path $PSScriptRoot 'Cove.exe') -ArgumentList ($arguments -join ' ') -Wait -PassThru -WindowStyle Hidden
    if ($process.ExitCode -ne 0) { throw 'Operacao nao concluida; nenhum banco foi substituido.' }
    Write-Host 'Concluido. Arquivos locais em:'
    Write-Host $output
    if ($env:HONJI_NONINTERACTIVE -ne '1') { Read-Host 'Pressione Enter para fechar' | Out-Null }
    exit 0
} catch {
    Write-Host 'Nao foi possivel concluir. Confira os caminhos e a versao do banco; nada foi substituido.'
    if ($env:HONJI_NONINTERACTIVE -ne '1') { Read-Host 'Pressione Enter para fechar' | Out-Null }
    exit 3
}
