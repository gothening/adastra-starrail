param([string[]]$ResourceRoots = @())
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path $PSScriptRoot -Parent
$report = [System.Collections.Generic.List[object]]::new()
function Add-Result($Name, $Status, $Evidence) {
    $report.Add([pscustomobject]@{ resource=$Name; status=$Status; evidence=@($Evidence) })
}
$python = Get-Command python.exe -ErrorAction SilentlyContinue
Add-Result 'Python 3 (download/test helpers)' $(if ($python) {'candidate'} else {'missing'}) $(if ($python) {$python.Source} else {'Required for Python helpers only'})

# Explicit directories and standard development-tool locations only.
$roots = @($projectRoot)
foreach ($path in $ResourceRoots) {
    $resolved = (Resolve-Path -LiteralPath $path).Path
    $roots += $resolved
}
$javaCandidates = @()
if ($env:JAVA_HOME) { $javaCandidates += Join-Path $env:JAVA_HOME 'bin/java.exe' }
$javaCommand = Get-Command java.exe -ErrorAction SilentlyContinue
if ($javaCommand) { $javaCandidates += $javaCommand.Source }
if (Test-Path -LiteralPath (Join-Path $projectRoot '.toolchain')) {
    $javaCandidates += Get-ChildItem -LiteralPath (Join-Path $projectRoot '.toolchain') -Directory |
        ForEach-Object { Join-Path $_.FullName 'bin/java.exe' }
}
foreach ($path in $ResourceRoots) {
    $javaCandidates += Join-Path $path 'bin/java.exe'
}
$javaFound = @()
foreach ($java in ($javaCandidates | Select-Object -Unique)) {
    if (!(Test-Path -LiteralPath $java)) { continue }
    $version = (& $java -version 2>&1 | Out-String).Trim()
    $javac = Join-Path (Split-Path $java -Parent) 'javac.exe'
    if ($version -match 'version "21[.+"]' -and (Test-Path -LiteralPath $javac)) {
        $javaFound += [pscustomobject]@{ path=$java; version=$version }
    }
}
Add-Result 'JDK 21' $(if ($javaFound.Count) {'available'} else {'missing'}) $javaFound

$cacheRoots = @((Join-Path $projectRoot '.gradle-user-home'))
if ($env:GRADLE_USER_HOME) { $cacheRoots += $env:GRADLE_USER_HOME }
$cacheRoots += Join-Path $env:USERPROFILE '.gradle'
$cacheRoots += $ResourceRoots
$cacheRoots = @($cacheRoots | Select-Object -Unique | Where-Object { Test-Path -LiteralPath $_ })
$gradle = @()
foreach ($cache in $cacheRoots) {
    $wrapper = Join-Path $cache 'wrapper/dists/gradle-9.2.1-bin'
    if (Test-Path -LiteralPath $wrapper) {
        $gradle += Get-ChildItem -LiteralPath $wrapper -Filter gradle.bat -Recurse -File | ForEach-Object FullName
    }
}
Add-Result 'Gradle 9.2.1' $(if ($gradle.Count) {'candidate'} else {'missing'}) $gradle
Add-Result 'Gradle dependency caches' 'candidate' $cacheRoots

$lock = Get-Content -Raw -LiteralPath (Join-Path $projectRoot 'handoff/resource-checks.json') | ConvertFrom-Json
foreach ($item in $lock) {
    $matches = @()
    foreach ($root in $roots) {
        foreach ($relative in $item.paths) {
            $path = Join-Path $root $relative
            if ((Test-Path -LiteralPath $path -PathType Leaf) -and
                (Get-FileHash -LiteralPath $path -Algorithm $item.algorithm).Hash -eq $item.hash) {
                $matches += $path
            }
        }
    }
    Add-Result $item.name $(if ($matches.Count) {'available'} else {'missing'}) $matches
}
$index = Join-Path $projectRoot '.toolchain/asset-index-17.json'
if (!(Test-Path -LiteralPath $index)) { $index = Join-Path $projectRoot 'handoff/metadata/asset-index-17.json' }
if ((Test-Path -LiteralPath $index) -and
    (Get-FileHash -LiteralPath $index -Algorithm SHA1).Hash -eq '4CA8E1A1EDD37A703C5D1594F71D409852CD9770') {
    $objects = (Get-Content -Raw -LiteralPath $index | ConvertFrom-Json).objects
    $hashes = @($objects.PSObject.Properties.Value.hash | Select-Object -Unique)
    $found = 0
    foreach ($hash in $hashes) {
        foreach ($root in $roots) {
            $path = Join-Path $root ('run/independent-assets/objects/' + $hash.Substring(0,2) + '/' + $hash)
            if ((Test-Path -LiteralPath $path) -and (Get-FileHash -LiteralPath $path -Algorithm SHA1).Hash -eq $hash) {
                $found++
                break
            }
        }
    }
    Add-Result 'Minecraft assets 17' $(if ($found -eq $hashes.Count) {'available'} else {'partial'}) "$found/$($hashes.Count) verified"
} else {
    Add-Result 'Minecraft assets 17' 'missing' 'Verified index needed for object validation'
}
$output = Join-Path $projectRoot 'handoff/environment-report.json'
$report | ConvertTo-Json -Depth 6 | Set-Content -LiteralPath $output -Encoding utf8
$report | Select-Object resource,status | Format-Table -AutoSize
Write-Output "Detection report saved to $output"
