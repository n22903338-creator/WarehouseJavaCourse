$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $MyInvocation.MyCommand.Path
$localJdk = Get-ChildItem -LiteralPath (Join-Path $project 'toolchain') -Directory -Filter 'jdk-*' -ErrorAction SilentlyContinue | Select-Object -First 1
$jdkPath = if ($localJdk) { $localJdk.FullName } elseif ($env:JAVA_HOME) { $env:JAVA_HOME } else { throw 'Нужен JDK 21' }
if (-not (Test-Path (Join-Path $project 'build\warehouse-client.jar'))) { & (Join-Path $project 'build.ps1') }
& (Join-Path $jdkPath 'bin\javaw.exe') -cp (Join-Path $project 'build\warehouse-client.jar') by.bsuir.warehouse.client.ClientMain
