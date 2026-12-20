$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $MyInvocation.MyCommand.Path
& (Join-Path $project 'build.ps1')
$jdk = Get-ChildItem -LiteralPath (Join-Path $project 'toolchain') -Directory -Filter 'jdk-*' | Select-Object -First 1
if (-not $jdk) { throw 'Для теста нужен JDK в toolchain' }
$out = Join-Path $project 'build\test-classes'
New-Item -ItemType Directory -Path $out -Force | Out-Null
& (Join-Path $jdk.FullName 'bin\javac.exe') -encoding UTF-8 -cp ((Join-Path $project 'build\warehouse-server.jar') + ';' + (Join-Path $project 'build\warehouse-client.jar')) -d $out (Join-Path $project 'src\test\java\by\bsuir\warehouse\server\SmokeTest.java')
if ($LASTEXITCODE -ne 0) { throw 'Тест не скомпилирован' }
& (Join-Path $jdk.FullName 'bin\java.exe') -cp ($out + ';' + (Join-Path $project 'build\warehouse-server.jar')) by.bsuir.warehouse.server.SmokeTest
if ($LASTEXITCODE -ne 0) { throw 'Тест не прошёл' }
& (Join-Path $jdk.FullName 'bin\javac.exe') --release 8 -encoding UTF-8 -cp (Join-Path $project 'build\warehouse-client.jar') -d $out (Join-Path $project 'src\test\java\by\bsuir\warehouse\client\ClientCompatTest.java') (Join-Path $project 'src\test\java\by\bsuir\warehouse\client\ClientWindowSmoke.java') (Join-Path $project 'src\test\java\by\bsuir\warehouse\client\TutorialSmoke.java')
if ($LASTEXITCODE -ne 0) { throw 'Java 8-тест не скомпилирован' }
$java8 = if ($env:JAVA8_HOME) { Join-Path $env:JAVA8_HOME 'bin\java.exe' } else { 'C:\Program Files\Java\jre1.8.0_441\bin\java.exe' }
if (-not (Test-Path -LiteralPath $java8)) { throw 'Для проверки совместимости задайте JAVA8_HOME' }
& $java8 -cp ($out + ';' + (Join-Path $project 'build\warehouse-client.jar')) by.bsuir.warehouse.client.ClientCompatTest
if ($LASTEXITCODE -ne 0) { throw 'Java 8-тест не прошёл' }
& $java8 -cp ($out + ';' + (Join-Path $project 'build\warehouse-client.jar')) by.bsuir.warehouse.client.ClientWindowSmoke
if ($LASTEXITCODE -ne 0) { throw 'Swing-окно Java 8 не создано' }
& $java8 -cp ($out + ';' + (Join-Path $project 'build\warehouse-client.jar')) by.bsuir.warehouse.client.TutorialSmoke
if ($LASTEXITCODE -ne 0) { throw 'Обучение Java 8 не прошло проверку' }
& (Join-Path $jdk.FullName 'bin\javac.exe') -encoding UTF-8 -cp ((Join-Path $project 'build\warehouse-demo-server.jar') + ';' + (Join-Path $project 'build\warehouse-client.jar')) -d $out (Join-Path $project 'src\test\java\by\bsuir\warehouse\serverdemo\DemoServerSmoke.java')
if ($LASTEXITCODE -ne 0) { throw 'Тест DEMO-сервера не скомпилирован' }
$env:WAREHOUSE_DEMO_PASSWORD = 'TestDemoPassword!123'
& (Join-Path $jdk.FullName 'bin\java.exe') -cp ($out + ';' + (Join-Path $project 'build\warehouse-demo-server.jar')) by.bsuir.warehouse.serverdemo.DemoServerSmoke
if ($LASTEXITCODE -ne 0) { throw 'DEMO-сервер разрешил запись' }
