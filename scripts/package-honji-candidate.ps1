$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$dev = Join-Path (Split-Path $repo -Parent) '.cove-dev'
$native = Join-Path $dev 'official-mpv-2.dll'
foreach ($required in @($native, (Join-Path $dev 'official-base-verification.json'))) {
    if (!(Test-Path -LiteralPath $required)) { throw "Missing prepared dependency: $required" }
}
Push-Location $repo
try {
    $revision = (& git rev-parse HEAD).Trim()
    # jpackage's native writable check rejects the brokered workspace directory;
    # build in this process's temporary directory, then copy the finished image.
    $packageOutput = Join-Path ([IO.Path]::GetTempPath()) ('honji-image-' + [guid]::NewGuid().ToString('N'))
    New-Item -ItemType Directory -Path $packageOutput | Out-Null
    & "$PSScriptRoot\honji-dev.ps1" ':desktop:createDistributable' '-PhonjiCandidate=true' "-PhonjiPackageOutput=$packageOutput"
    if ($LASTEXITCODE -ne 0) { throw 'Distributable build failed; see the build log.' }
    $image = Join-Path $packageOutput 'main\app\Cove'
    if (!(Test-Path -LiteralPath (Join-Path $image 'Cove.exe'))) { throw 'Expected app image not found.' }
    $destination = Join-Path $dev ("dist\HONJI-Cove-" + $revision.Substring(0,7) + '-' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
    if (Test-Path -LiteralPath $destination) { throw 'Candidate folder already exists; nothing was overwritten.' }
    New-Item -ItemType Directory -Path (Split-Path $destination) -Force | Out-Null
    Copy-Item -LiteralPath $image -Destination $destination -Recurse
    Copy-Item -LiteralPath $native -Destination (Join-Path $destination 'mpv-2.dll')
    foreach ($name in @('honji-data','honji-home','honji-tmp','honji-home\AppData\Roaming','honji-home\AppData\Local')) {
        New-Item -ItemType Directory -Path (Join-Path $destination $name) -Force | Out-Null
    }
    New-Item -ItemType File -Path (Join-Path $destination 'honji-empty.env') | Out-Null
    $configuration = Join-Path $destination 'app\Cove.cfg'
    $text = [IO.File]::ReadAllText($configuration)
    if ($text -notmatch '(?m)^\[JavaOptions\]\r?$') { throw 'JavaOptions section missing.' }
    $options = @(
        '[JavaOptions]',
        'java-options=-Dcove.isolated=true',
        'java-options=-Dcove.honji.production=true',
        'java-options=-Dcove.data.dir=$APPDIR\..\honji-data',
        'java-options=-Dcove.port=16969',
        'java-options=-Duser.home=$APPDIR\..\honji-home',
        'java-options=-Djava.io.tmpdir=$APPDIR\..\honji-tmp'
    ) -join "`r`n"
    $text = [regex]::Replace($text, '(?m)^\[JavaOptions\]\r?$', [System.Text.RegularExpressions.MatchEvaluator]{param($match) $options})
    [IO.File]::WriteAllText($configuration, $text)
    # Replace the legacy environment-resetting launcher with the explicit local
    # configuration entry point. No key is bundled or read during packaging.
    $launcher = "@echo off`r`npowershell.exe -NoProfile -ExecutionPolicy Bypass -File `"%~dp0candidate-launch.ps1`" %*`r`nexit /b %errorlevel%`r`n"
    [IO.File]::WriteAllText((Join-Path $destination 'INICIAR-HONJI.cmd'), $launcher, [Text.Encoding]::ASCII)
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'candidate-launch.ps1') -Destination $destination
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'candidate-diagnose.ps1') -Destination $destination
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'candidate-data.ps1') -Destination $destination
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'candidate-import.ps1') -Destination $destination
    foreach ($entry in @(@('IMPORTAR-ASSISTIDOS.cmd','finished'),@('IMPORTAR-WATCHLIST.cmd','watch_later'))) {
        $command = "@echo off`r`npowershell.exe -NoProfile -ExecutionPolicy Bypass -File `"%~dp0candidate-import.ps1`" -Kind $($entry[1])`r`nexit /b %errorlevel%`r`n"
        [IO.File]::WriteAllText((Join-Path $destination $entry[0]),$command,[Text.Encoding]::ASCII)
    }
    foreach ($entry in @(@('BACKUP-DADOS.cmd','Backup'),@('EXPORTAR-LETTERBOXD.cmd','Export'))) {
        $command = "@echo off`r`npowershell.exe -NoProfile -ExecutionPolicy Bypass -File `"%~dp0candidate-data.ps1`" -Action $($entry[1])`r`nexit /b %errorlevel%`r`n"
        [IO.File]::WriteAllText((Join-Path $destination $entry[0]),$command,[Text.Encoding]::ASCII)
    }
    $diagnostic = "@echo off`r`npowershell.exe -NoProfile -ExecutionPolicy Bypass -File `"%~dp0candidate-diagnose.ps1`" %*`r`nexit /b %errorlevel%`r`n"
    [IO.File]::WriteAllText((Join-Path $destination 'DIAGNOSTICAR-INICIO.cmd'), $diagnostic, [Text.Encoding]::ASCII)
    [IO.File]::WriteAllText((Join-Path $destination 'LEIA-ME.txt'), @'
HONJI Cove - candidato para homologacao, nao release aprovada
1. Abra Cove.exe diretamente; INICIAR-HONJI.cmd permanece opcional para diagnostico.
2. Edite %LOCALAPPDATA%\HONJI-Cove\tmdb.env (fora do OneDrive).
3. Preencha TMDB_API_KEY= com sua propria chave TMDB API v3 de 32 caracteres; salve.
4. Abra Cove.exe novamente. Nao envie sua chave ao agente.
5. Confirme se a janela e a Home abrem; informe apenas o resultado ou erro sem chave.
Nao substitua a instalacao pessoal. Portas 16969/16970.
F11 alterna fullscreen em toda a janela principal, inclusive fora do player.
A base de uso normal fica em %LOCALAPPDATA%\HONJI-Cove\data e e reutilizada pelos proximos candidatos.
BACKUP-DADOS.cmd cria snapshot local; ha tambem backup diario antes de abrir a base
de continuidade. EXPORTAR-LETTERBOXD.cmd exporta filmes assistidos/watchlist do
perfil ativo. Nada e publicado; nenhum banco existente e substituido.
IMPORTAR-ASSISTIDOS.cmd e IMPORTAR-WATCHLIST.cmd abrem CSV oficial e mostram
previa antes de gravar no perfil ativo. Feche o Cove antes de confirmar a gravacao.
Correspondencias ambiguas e conflitos sao preservados para revisao local.
Restauracao segura por --restore-data backup.db NOVO_CAMINHO\cove.db; nao sobrescreve.
Nao importa perfis. Nao inclui chave oficial nem pessoal. Sem atualizador automatico.
Fullscreen corrigido na mesma janela, sem modo exclusivo. Testes nativos Windows
aprovados (normal/maximizada, geometria e foco); player sintetico validou entrada
e saida por F, clique duplo e botao. Outros DPI/monitores continuam pendentes.
GUI com chave valida ainda depende de homologacao.
Inclui: resolucoes antes das fontes, badge da release realmente usada, idiomas ocultos
por perfil em Interface > Audio / subtitles, prioridade de legendas antes do limite,
retomada 3 s antes ao trocar fonte, delay sem limite de 10 s, timer de pulo configuravel
em Segments (padrao 3 s), cancelamento so daquele segmento/reproducao, restauracao
individual de linhas e filtros LOCAIS dentro de catalogos (somente itens carregados).
Home preserva recomendacoes ja compostas nesta visita; dados de biblioteca atualizam.
Pos-creditos: aviso apenas quando informado pela API, sem inventar total de cenas.
Nao foi demonstrada reducao da espera real dos torrents nem mais dublagens disponiveis.
Opcional: DIAGNOSTICAR-INICIO.cmd mede tempos por provedor e preparacao/primeiro
bloco do torrent. Ao fechar, gera DIAGNOSTICO-INICIO.txt apenas com etapas e numeros,
sem chave, titulo ou URL. Cache nao representa nova consulta; zero resultados pode
significar ausencia, erro ou timeout. Nao e medicao do primeiro quadro ou da rede.
Opcional: addon de legendas https://opensubtitles-v3.strem.io/manifest.json ; manifest
verificado, cobertura de cada titulo depende do provedor. Nao instala addons sozinho.
Base/licencas: https://github.com/coveninja/cove ; libmpv oficial v1.6.0 sem alteracoes.
'@)
    Get-ChildItem -LiteralPath $repo -File | Where-Object Name -Match '^LICENSE' | ForEach-Object {
        Copy-Item -LiteralPath $_.FullName -Destination (Join-Path $destination $_.Name)
    }
    # Export mode returns before application/window startup. Keep environment data
    # isolated too, so a failed property expansion cannot reach a personal store.
    $env:COVE_DATA_DIR = Join-Path $destination 'fallback-data'
    $env:APPDATA = Join-Path $destination 'honji-home\AppData\Roaming'
    $env:LOCALAPPDATA = Join-Path $destination 'honji-home\AppData\Local'
    $env:TEMP = Join-Path $destination 'honji-tmp'
    $env:TMP = $env:TEMP
    $env:JAVA_TOOL_OPTIONS = $null
    $process = Start-Process -FilePath (Join-Path $destination 'Cove.exe') -ArgumentList '--export-legacy' -WindowStyle Hidden -Wait -PassThru
    if ($process.ExitCode -ne 0) { throw "Non-graphical candidate check failed: $($process.ExitCode)" }
    if (!(Test-Path -LiteralPath (Join-Path $destination 'honji-data\cove.db'))) { throw 'Packaged data isolation was not confirmed.' }
    if (Test-Path -LiteralPath (Join-Path $destination 'fallback-data\cove.db')) { throw 'Inherited environment overrode packaged isolation.' }
    # Exercise precisely the delivered entry point, with synthetic input only.
    $previousConfig = $env:HONJI_CONFIG_FILE
    try {
        $env:HONJI_CONFIG_FILE = Join-Path $packageOutput 'synthetic-config.env'
        [IO.File]::WriteAllText($env:HONJI_CONFIG_FILE, "TMDB_API_KEY=`r`n")
        $missing = & (Join-Path $destination 'INICIAR-HONJI.cmd') '--honji-check-config' 2>&1 | Out-String
        if ($LASTEXITCODE -ne 2 -or $missing -notmatch 'HONJI_CONFIG_DETECTED=false' -or $missing -notmatch 'Configuracao TMDB ausente') { throw 'Missing configuration check failed.' }
        [IO.File]::WriteAllText($env:HONJI_CONFIG_FILE, ('TMDB_API_KEY=' + ('a' * 32)))
        $sentinel = & (Join-Path $destination 'INICIAR-HONJI.cmd') '--honji-check-config' 2>&1 | Out-String
        if ($LASTEXITCODE -ne 0 -or $sentinel -notmatch 'HONJI_CONFIG_DETECTED=true' -or $sentinel -notmatch 'HONJI_ENV_FILE_PRESENT=true') { throw 'Synthetic backend configuration propagation failed.' }
        $diagnosticProbe = & (Join-Path $destination 'DIAGNOSTICAR-INICIO.cmd') '--honji-check-config' 2>&1 | Out-String
        if ($LASTEXITCODE -ne 0 -or $diagnosticProbe -notmatch 'HONJI_CONFIG_DETECTED=true') { throw 'Diagnostic entry point configuration check failed.' }
        # Exercise the native executable without the CMD or pre-set application variables.
        $directRoot = Join-Path $packageOutput 'direct-local'
        $directConfig = Join-Path $directRoot 'HONJI-Cove'
        New-Item -ItemType Directory -Path $directConfig -Force | Out-Null
        [IO.File]::WriteAllText((Join-Path $directConfig 'tmdb.env'), ('TMDB_API_KEY=' + ('a' * 32)))
        $direct = New-Object System.Diagnostics.ProcessStartInfo
        $direct.FileName = Join-Path $destination 'Cove.exe'
        $direct.WorkingDirectory = $packageOutput
        $direct.Arguments = '--honji-check-config'
        $direct.UseShellExecute = $false
        $direct.CreateNoWindow = $true
        $direct.RedirectStandardOutput = $true
        $direct.RedirectStandardError = $true
        foreach ($name in @($direct.EnvironmentVariables.Keys)) {
            if ($name -match '^(COVE_|HONJI_|TMDB_API_KEY$)') { $direct.EnvironmentVariables.Remove($name) }
        }
        $direct.EnvironmentVariables['LOCALAPPDATA'] = $directRoot
        $directProcess = [System.Diagnostics.Process]::Start($direct)
        $directOutput = $directProcess.StandardOutput.ReadToEnd()
        $directError = $directProcess.StandardError.ReadToEnd()
        $directProcess.WaitForExit()
        if ($directProcess.ExitCode -ne 0 -or $directOutput -notmatch 'HONJI_CONFIG_DETECTED=true' -or $directOutput -notmatch 'HONJI_ENV_FILE_PRESENT=true') {
            throw 'Direct executable could not locate the external TMDB configuration.'
        }
        Write-Output 'DIRECT_EXE_CONFIG_OK no-app-environment no-network no-GUI'
        Write-Output 'LAUNCHER_CONFIG_CHECKS_OK missing=explicit-error sentinel=detected no-network no-GUI'
    } finally { $env:HONJI_CONFIG_FILE = $previousConfig }
    $info = [ordered]@{
        base = 'Cove v1.6.0'
        sourceCommit = $revision
        branch = (& git branch --show-current).Trim()
        officialBase = Get-Content (Join-Path $dev 'official-base-verification.json') -Raw | ConvertFrom-Json
        check = 'export-legacy: exit 0; package-owned database created; no application window'
        graphicalValidation = 'pending'
        configurationValidation = 'Delivered CMD: empty config exit 2 and explicit instruction; synthetic config detected exit 0. No API authentication tested. No secrets bundled.'
        fullscreen = 'Same-HWND nonexclusive fix: native normal/maximized geometry, restoration and focus passed; synthetic player completed six transitions using F, central double-click and button, including button exit. Mixed-DPI/multimonitor pending.'
        exeSha256 = (Get-FileHash -LiteralPath (Join-Path $destination 'Cove.exe') -Algorithm SHA256).Hash
    }
    $info | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath (Join-Path $destination 'BUILD-HONJI.json')
    $destination | Set-Content -LiteralPath (Join-Path $dev 'last-candidate.txt')
    Write-Output "CANDIDATE_OK $destination"
} finally {
    Pop-Location
}
