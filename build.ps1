$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $MyInvocation.MyCommand.Path
$localJdk = Get-ChildItem -LiteralPath (Join-Path $project 'toolchain') -Directory -Filter 'jdk-*' -ErrorAction SilentlyContinue | Select-Object -First 1
$jdkPath = if ($localJdk) { $localJdk.FullName } elseif ($env:JAVA_HOME) { $env:JAVA_HOME } else { throw 'Установите JDK 21 или укажите JAVA_HOME' }
$clientOut = Join-Path $project 'build\client-classes'
$serverOut = Join-Path $project 'build\server-classes'
$demoServerOut = Join-Path $project 'build\demo-server-classes'
New-Item -ItemType Directory -Path $clientOut,$serverOut,$demoServerOut -Force | Out-Null
$clientSources = Get-ChildItem -LiteralPath (Join-Path $project 'src\main\java\by\bsuir\warehouse\client'),(Join-Path $project 'src\main\java\by\bsuir\warehouse\common') -Filter '*.java' -Recurse | ForEach-Object FullName
$serverSources = Get-ChildItem -LiteralPath (Join-Path $project 'src\main\java\by\bsuir\warehouse\server') -Filter '*.java' -Recurse | ForEach-Object FullName
$demoServerSources = Get-ChildItem -LiteralPath (Join-Path $project 'src\main\java\by\bsuir\warehouse\serverdemo') -Filter '*.java' -Recurse | ForEach-Object FullName
$pdfbox = Join-Path $project 'lib\pdfbox-app-3.0.3.jar'
& (Join-Path $jdkPath 'bin\javac.exe') --release 8 -encoding UTF-8 -cp $pdfbox -d $clientOut $clientSources
if ($LASTEXITCODE -ne 0) { throw 'Ошибка компиляции Java 8-клиента' }
& (Join-Path $jdkPath 'bin\javac.exe') -encoding UTF-8 -cp $clientOut -d $serverOut $serverSources
if ($LASTEXITCODE -ne 0) { throw 'Ошибка компиляции Java-сервера' }
& (Join-Path $jdkPath 'bin\javac.exe') -encoding UTF-8 -cp $clientOut -d $demoServerOut $demoServerSources
if ($LASTEXITCODE -ne 0) { throw 'Ошибка компиляции DEMO-сервера' }
& (Join-Path $jdkPath 'bin\jar.exe') --create --file (Join-Path $project 'build\warehouse-client.jar') --main-class by.bsuir.warehouse.client.ClientMain -C $clientOut by\bsuir\warehouse\client -C $clientOut by\bsuir\warehouse\common
if ($LASTEXITCODE -ne 0) { throw 'Ошибка упаковки клиента' }
& (Join-Path $jdkPath 'bin\jar.exe') --create --file (Join-Path $project 'build\warehouse-server.jar') --main-class by.bsuir.warehouse.server.ServerMain -C $serverOut by\bsuir\warehouse\server -C $clientOut by\bsuir\warehouse\common
if ($LASTEXITCODE -ne 0) { throw 'Ошибка упаковки сервера' }
& (Join-Path $jdkPath 'bin\jar.exe') --create --file (Join-Path $project 'build\warehouse-demo-server.jar') --main-class by.bsuir.warehouse.serverdemo.DemoServerMain -C $demoServerOut by\bsuir\warehouse\serverdemo -C $clientOut by\bsuir\warehouse\common
if ($LASTEXITCODE -ne 0) { throw 'Ошибка упаковки DEMO-сервера' }
Write-Output 'Готово: клиентский, полный серверный и DEMO-серверный JAR'
