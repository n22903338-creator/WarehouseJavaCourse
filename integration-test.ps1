$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $MyInvocation.MyCommand.Path
$mysqlBase = Join-Path $project 'mysql-portable\PFiles64\MySQL\MySQL Server 8.4'
$mysqlData = if ($env:WAREHOUSE_TEST_DATADIR) { $env:WAREHOUSE_TEST_DATADIR } else { Join-Path $project 'mysql-test-fresh' }
$mysqlData = [IO.Path]::GetFullPath($mysqlData)
if (-not $mysqlData.StartsWith($project + '\',[StringComparison]::OrdinalIgnoreCase) -or
    -not (Split-Path $mysqlData -Leaf).StartsWith('mysql-test-',[StringComparison]::OrdinalIgnoreCase)) {
    throw 'Тестовый каталог должен находиться в проекте и называться mysql-test-*'
}
$mysqlPort = if ($env:WAREHOUSE_TEST_PORT) { [int]$env:WAREHOUSE_TEST_PORT } else { 33307 }
$mysqld = Join-Path $mysqlBase 'bin\mysqld.exe'
$mysql = Join-Path $mysqlBase 'bin\mysql.exe'
$jdk = Get-ChildItem -LiteralPath (Join-Path $project 'toolchain') -Directory -Filter 'jdk-*' | Select-Object -First 1
if (-not (Test-Path $mysqld) -or -not $jdk) { throw 'Нужны переносимые MySQL и JDK в папке проекта' }
& (Join-Path $project 'build.ps1')
$appPass = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(20))
$adminPass = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(20))
$env:WAREHOUSE_DB_URL = "jdbc:mysql://127.0.0.1:$mysqlPort/warehouse_course`?useUnicode=true&characterEncoding=utf8"
$env:WAREHOUSE_DB_USER = 'warehouse_app'
$env:WAREHOUSE_DB_PASSWORD = $appPass
$env:WAREHOUSE_ADMIN_PASSWORD = $adminPass
$dbLog = Join-Path $project 'build\mysql-test-console.log'
$dbProcess = Start-Process -FilePath $mysqld -ArgumentList @('--no-defaults',"--basedir=`"$mysqlBase`"","--datadir=`"$mysqlData`"","--port=$mysqlPort",'--bind-address=127.0.0.1','--console') -WindowStyle Hidden -PassThru -RedirectStandardOutput $dbLog -RedirectStandardError (Join-Path $project 'build\mysql-test-error.log')
try {
    Start-Sleep -Seconds 5
    $dbProcess.Refresh()
    if ($dbProcess.HasExited) {
        Get-Content -LiteralPath (Join-Path $project 'build\mysql-test-error.log') -Tail 30
        throw 'Тестовый mysqld не запустился'
    }
    $OutputEncoding = [Console]::OutputEncoding = [Text.UTF8Encoding]::new()
    $actualData = & $mysql --protocol=TCP --host=127.0.0.1 --port=$mysqlPort --user=root --batch --skip-column-names --execute='SELECT @@datadir'
    if ($LASTEXITCODE -ne 0 -or ($actualData.TrimEnd('/','\') -replace '/','\') -ne $mysqlData) { throw "Подключение не к тестовому каталогу MySQL: actual=$actualData expected=$mysqlData" }
    & $mysql --protocol=TCP --host=127.0.0.1 --port=$mysqlPort --user=root --execute='DROP DATABASE IF EXISTS warehouse_course'
    if ($LASTEXITCODE -ne 0) { throw 'Не удалось очистить тестовую БД' }
    Get-Content -LiteralPath (Join-Path $project 'sql\schema.sql') -Raw -Encoding UTF8 | & $mysql --protocol=TCP --host=127.0.0.1 --port=$mysqlPort --user=root
    if ($LASTEXITCODE -ne 0) { throw 'Ошибка схемы MySQL' }
    $setup = "CREATE USER IF NOT EXISTS 'warehouse_app'@'127.0.0.1' IDENTIFIED BY '$appPass'; ALTER USER 'warehouse_app'@'127.0.0.1' IDENTIFIED BY '$appPass'; GRANT SELECT,INSERT,UPDATE,DELETE ON warehouse_course.* TO 'warehouse_app'@'127.0.0.1';"
    & $mysql --protocol=TCP --host=127.0.0.1 --port=$mysqlPort --user=root --execute=$setup
    if ($LASTEXITCODE -ne 0) { throw 'Ошибка пользователя MySQL' }
    $serverCp = (Join-Path $project 'build\warehouse-server.jar') + ';' + (Join-Path $project 'lib\mysql-connector-j-9.7.0.jar')
    $server = Start-Process -FilePath (Join-Path $jdk.FullName 'bin\java.exe') -ArgumentList @('-cp',('"'+$serverCp+'"'),'by.bsuir.warehouse.server.ServerMain') -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $project 'build\server-test.out.log') -RedirectStandardError (Join-Path $project 'build\server-test.err.log')
    try {
        Start-Sleep -Seconds 4
        $testOut = Join-Path $project 'build\test-classes'
        New-Item -ItemType Directory -Path $testOut -Force | Out-Null
        & (Join-Path $jdk.FullName 'bin\javac.exe') --release 8 -encoding UTF-8 -cp (Join-Path $project 'build\warehouse-client.jar') -d $testOut (Join-Path $project 'src\test\java\by\bsuir\warehouse\integration\IntegrationTest.java')
        if ($LASTEXITCODE -ne 0) { throw 'Интеграционный тест не скомпилирован' }
        & (Join-Path $jdk.FullName 'bin\java.exe') -cp ($testOut + ';' + (Join-Path $project 'build\warehouse-client.jar')) by.bsuir.warehouse.integration.IntegrationTest
        if ($LASTEXITCODE -ne 0) { throw 'Интеграционный тест не прошёл' }
    } finally { $server.Refresh(); if (-not $server.HasExited) { Stop-Process -Id $server.Id } }
} finally { $dbProcess.Refresh(); if (-not $dbProcess.HasExited) { Stop-Process -Id $dbProcess.Id } }
