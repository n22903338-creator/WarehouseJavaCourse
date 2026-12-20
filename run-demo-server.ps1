$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $MyInvocation.MyCommand.Path
$jdk = Get-ChildItem -LiteralPath (Join-Path $project 'toolchain') -Directory -Filter 'jdk-*' -ErrorAction SilentlyContinue | Select-Object -First 1
$localRuntime = Join-Path $project 'runtime'
$jdkPath = if (Test-Path (Join-Path $localRuntime 'bin\java.exe')) { $localRuntime } elseif ($jdk) { $jdk.FullName } elseif ($env:JAVA_HOME) { $env:JAVA_HOME } else { throw 'Нужен JDK 21' }
if (-not $env:WAREHOUSE_DB_PASSWORD) { $env:WAREHOUSE_DB_PASSWORD = 'AppPassword_123!' }
if (-not $env:WAREHOUSE_DEMO_PASSWORD) { $env:WAREHOUSE_DEMO_PASSWORD = 'DemoPassword_123!' }
if (-not $env:WAREHOUSE_DB_USER) { $env:WAREHOUSE_DB_USER = 'warehouse_app' }
if (-not (Test-Path (Join-Path $project 'build\warehouse-demo-server.jar'))) { & (Join-Path $project 'build.ps1') }
$cp = (Join-Path $project 'build\warehouse-demo-server.jar') + ';' + (Join-Path $project 'lib\mysql-connector-j-9.7.0.jar')
& (Join-Path $jdkPath 'bin\java.exe') -cp $cp by.bsuir.warehouse.serverdemo.DemoServerMain
