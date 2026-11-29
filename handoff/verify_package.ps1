$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$manifest = Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot 'files-sha256.json') | ConvertFrom-Json
$checked = 0
foreach ($item in $manifest) {
    $path = Join-Path $root $item.path
    if (!(Test-Path -LiteralPath $path -PathType Leaf)) { throw "Missing package file: $($item.path)" }
    if ((Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash -ne $item.sha256) {
        throw "Package file checksum mismatch: $($item.path)"
    }
    $checked++
}
Write-Output "PASS $checked package files verified."
