param(
    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]] $GradleArguments
)
$ErrorActionPreference = 'Stop'
$repo = Split-Path $PSScriptRoot -Parent
$dev = Join-Path (Split-Path $repo -Parent) '.cove-dev'
$jdk = $env:HONJI_JDK_HOME
if (!$jdk) {
    $jdk = (Get-ChildItem (Join-Path $dev 'jdk21') -Directory | Select-Object -First 1).FullName
}
if (!$jdk -or !(Test-Path (Join-Path $jdk 'bin\java.exe'))) {
    throw 'Install JDK 21 locally and set HONJI_JDK_HOME to its directory.'
}
$sandbox = Join-Path $dev 'sandbox'
foreach ($folder in @('data','home','tmp','roaming','local','runtime','gradle')) {
    New-Item -ItemType Directory -Path (Join-Path $sandbox $folder) -Force | Out-Null
}
# This script only changes this process and children. Run in a dedicated PowerShell.
$env:JAVA_HOME = $jdk
$env:GRADLE_USER_HOME = Join-Path $dev 'gradle'
$env:COVE_DATA_DIR = Join-Path $sandbox 'data'
$env:HONJI_DATA_DIR = $null
$env:COVE_ENV_FILE = Join-Path $sandbox 'empty.env'
if (!(Test-Path $env:COVE_ENV_FILE)) { New-Item -ItemType File -Path $env:COVE_ENV_FILE | Out-Null }
$env:APPDATA = Join-Path $sandbox 'roaming'
$env:LOCALAPPDATA = Join-Path $sandbox 'local'
$env:USERPROFILE = Join-Path $sandbox 'home'
$env:TEMP = Join-Path $sandbox 'tmp'
$env:TMP = $env:TEMP
$env:XDG_RUNTIME_DIR = Join-Path $sandbox 'runtime'
$env:JAVA_TOOL_OPTIONS = "-Duser.home=`"$sandbox\home`" -Djava.io.tmpdir=`"$sandbox\tmp`""
foreach ($name in @('TMDB_API_KEY','SUPABASE_URL','SUPABASE_PUBLISHABLE_KEY','TRAKT_CLIENT_ID','TRAKT_CLIENT_SECRET','SIMKL_CLIENT_ID','UPDATE_PUBLIC_KEYS','PLUGIN_PUBLIC_KEYS','PLUGIN_CATALOG_API_BASE','COVE_API_BASE','COVE_REMOTE_ADDR')) {
    [Environment]::SetEnvironmentVariable($name, $null, 'Process')
}
$env:COVE_BACKEND_MODE = 'fixtures'
Push-Location (Join-Path $repo 'app')
try {
    & '.\gradlew.bat' @GradleArguments '--no-daemon' '--console=plain' '-Pkotlin.compiler.execution.strategy=in-process' '-Pkotlin.incremental=false' '-Dorg.gradle.parallel=false'
    $result = $LASTEXITCODE
} finally {
    Pop-Location
}
exit $result
