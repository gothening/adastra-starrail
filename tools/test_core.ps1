param([string]$JavaHome = $env:JAVA_HOME)
$ErrorActionPreference='Stop'
if (!$JavaHome) { throw 'Set JAVA_HOME to a standalone JDK 21 first.' }
$projectRoot=Split-Path $PSScriptRoot -Parent
$testOutput=Join-Path $projectRoot 'build\core-tests'
New-Item -ItemType Directory -Path $testOutput -Force | Out-Null
& (Join-Path $JavaHome 'bin\javac.exe') -encoding UTF-8 -d $testOutput (Join-Path $projectRoot 'src\main\java\dev\adastra\starrail\common\structure\GridRotation.java') (Join-Path $projectRoot 'src\main\java\dev\adastra\starrail\common\structure\PlacementTransaction.java') (Join-Path $projectRoot 'tests\CoreRegression.java')
if($LASTEXITCODE -ne 0){throw 'Core regression compilation failed'}
& (Join-Path $JavaHome 'bin\java.exe') -cp $testOutput CoreRegression
if($LASTEXITCODE -ne 0){throw 'Core regressions failed'}
