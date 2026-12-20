$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $MyInvocation.MyCommand.Path
$localJdk = Get-ChildItem -LiteralPath (Join-Path $project 'toolchain') -Directory -Filter 'jdk-*' -ErrorAction SilentlyContinue | Select-Object -First 1
$jdkPath = if ($localJdk) { $localJdk.FullName } elseif ($env:JAVA_HOME) { $env:JAVA_HOME } else { throw 'Нужен JDK 21' }
if (-not $env:WAREHOUSE_DB_PASSWORD) { throw 'Задайте WAREHOUSE_DB_PASSWORD для MySQL' }
if (-not (Test-Path (Join-Path $project 'build\warehouse-server.jar'))) { & (Join-Path $project 'build.ps1') }
$classPath = (Join-Path $project 'build\warehouse-server.jar') + ';' + (Join-Path $project 'lib\mysql-connector-j-9.7.0.jar')
& (Join-Path $jdkPath 'bin\java.exe') -cp $classPath by.bsuir.warehouse.server.ServerMain
