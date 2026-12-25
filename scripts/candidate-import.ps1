param([ValidateSet('finished','watch_later')][string]$Kind='finished',[string]$InputFile,[switch]$Apply)
$ErrorActionPreference='Stop'
try {
    $privateRoot=Join-Path $env:LOCALAPPDATA 'HONJI-Cove'
    $portable = Test-Path -LiteralPath (Join-Path $PSScriptRoot 'honji-portable.mode')
    if ($portable) { $privateRoot=Join-Path $PSScriptRoot 'dados-portateis' }
    $data=$env:HONJI_DATA_DIR
    if ($portable) { $data=Join-Path $privateRoot 'data' }
    if (!$data) { $data=Join-Path $privateRoot 'data' }
    if (!$portable -and !(Test-Path -LiteralPath (Join-Path $data 'cove.db'))) { $data=Join-Path $PSScriptRoot 'honji-data' }
    $database=Join-Path $data 'cove.db'
    if (!(Test-Path -LiteralPath $database)) { throw 'Open Cove once before importing.' }
    $config=Join-Path $privateRoot 'tmdb.env'
    if (!(Test-Path -LiteralPath $config)) { throw 'TMDB configuration missing.' }
    if (!$InputFile) {
        Add-Type -AssemblyName System.Windows.Forms
        $picker=New-Object System.Windows.Forms.OpenFileDialog
        $picker.Filter='Letterboxd CSV (*.csv)|*.csv'
        $picker.Title=if($Kind -eq 'finished'){'Selecione ratings.csv ou watched.csv'}else{'Selecione watchlist.csv'}
        if($picker.ShowDialog() -ne [System.Windows.Forms.DialogResult]::OK){exit 0}
        $InputFile=$picker.FileName
    }
    if ((Get-Item -LiteralPath $InputFile).Length -gt 10000000) { throw 'CSV too large.' }
    $folder=Join-Path $privateRoot ('imports\csv-'+[guid]::NewGuid().ToString('N'))
    New-Item -ItemType Directory -Path $folder | Out-Null
    Copy-Item -LiteralPath $InputFile -Destination (Join-Path $folder 'source.csv')
    $preview=Join-Path $folder 'preview.csv'
    $env:COVE_ENV_FILE=$config
    $env:JAVA_TOOL_OPTIONS=$null
    $exe=Join-Path $PSScriptRoot 'Cove.exe'
    Write-Host 'Identificando filmes por titulo/ano no TMDB; avaliacoes e reviews ficam locais.'
    $arguments=@('--letterboxd-preview',('"'+$InputFile+'"'),$Kind,('"'+$preview+'"')) -join ' '
    $process=Start-Process $exe -ArgumentList $arguments -WindowStyle Hidden -Wait -PassThru -RedirectStandardOutput (Join-Path $folder 'preview-result.txt') -RedirectStandardError (Join-Path $folder 'preview-error.txt')
    if($process.ExitCode -ne 0 -or !(Test-Path -LiteralPath $preview)){throw 'Preview failed.'}
    $rows=@(Import-Csv -LiteralPath $preview)
    $matched=@($rows | Where-Object { $_.tmdbID -match '^[1-9][0-9]*$' }).Count
    $review=$rows.Count-$matched
    Write-Host "Correspondencias: $matched. Para revisao: $review. Previa local: $preview"
    if(!$matched){throw 'No safe matches.'}
    if(!$Apply) {
        Add-Type -AssemblyName System.Windows.Forms
        $answer=[System.Windows.Forms.MessageBox]::Show("Importar $matched correspondencias para o perfil ativo? Feche o Cove antes de continuar. $review itens ficarao para revisao. Registros conflitantes serao preservados. Previa: $preview",'Letterboxd - confirmar previa','YesNo','Question')
        if($answer -ne [System.Windows.Forms.DialogResult]::Yes){exit 0}
    }
    $arguments=@('--letterboxd-import-active',('"'+$preview+'"'),('"'+$database+'"')) -join ' '
    $process=Start-Process $exe -ArgumentList $arguments -WindowStyle Hidden -Wait -PassThru -RedirectStandardOutput (Join-Path $folder 'import-result.txt') -RedirectStandardError (Join-Path $folder 'import-error.txt')
    if($process.ExitCode -ne 0){throw 'Import failed; close Cove and retry.'}
    Get-Content -LiteralPath (Join-Path $folder 'import-result.txt')
    Write-Host "Importacao concluida com backup. Resultado e pendencias em $folder"
    if($env:HONJI_NONINTERACTIVE -ne '1'){Read-Host 'Pressione Enter para fechar' | Out-Null}
    exit 0
} catch {
    Write-Host 'Nao foi possivel concluir. Feche o Cove, confira configuracao e CSV. Nenhum registro existente foi substituido.'
    if($env:HONJI_NONINTERACTIVE -ne '1'){Read-Host 'Pressione Enter para fechar' | Out-Null}
    exit 3
}
