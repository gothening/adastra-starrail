param(
    [string[]]$Tasks = @('assemble'),
    [string]$JavaHome = $env:JAVA_HOME,
    [switch]$Offline
)
$ErrorActionPreference = 'Stop'
if (!$JavaHome) { throw 'Set JAVA_HOME to an independent JDK 21.' }
$root = Split-Path $PSScriptRoot -Parent
Push-Location $root
try {
    $env:JAVA_HOME = $JavaHome
    $env:GRADLE_USER_HOME = Join-Path $root '.gradle-user-home'
    & python tools/prepare_mojang_mirror.py
    if ($LASTEXITCODE) { throw 'Game artifact verification failed.' }
    $mirror = Start-Process python -ArgumentList '-m','http.server','27885','--bind','127.0.0.1','--directory','audit/build-mirror' -WindowStyle Hidden -PassThru
    try {
        $flags = @('-PlauncherManifestUrl=http://127.0.0.1:27885/version_manifest.json','-PpreferLocalMojang','--no-build-cache')
        if ($Offline) { $flags += '--offline' }
        & .\gradlew.bat @flags @Tasks
        $result = $LASTEXITCODE
    } finally { if (!$mirror.HasExited) { $mirror.Kill() } }
} finally { Pop-Location }
exit $result
