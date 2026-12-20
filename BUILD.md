# Сборка и запуск

Нужны JDK 21, MySQL Community Server 8.4 и MySQL Connector/J 9.7.0 (`lib/mysql-connector-j-9.7.0.jar`). Для разработки можно использовать JDK из `toolchain`; если его нет, задайте `JAVA_HOME`. Maven-проект описан в `pom.xml`, но локальная сборка без Maven работает через `build.ps1`.

## База данных

1. Запустите MySQL. Под администратором выполните `sql/schema.sql` (например, в консоли `mysql`: `SOURCE C:/Users/ACER/Downloads/WarehouseJavaCourse/sql/schema.sql;`).
2. Создайте отдельного пользователя приложения:

```sql
CREATE USER 'warehouse_app'@'localhost' IDENTIFIED BY 'ЗАМЕНИТЕ_СЛОЖНЫМ_ПАРОЛЕМ';
GRANT SELECT, INSERT, UPDATE, DELETE ON warehouse_course.* TO 'warehouse_app'@'localhost';
```

Для отдельного демо-сервера создайте **другого** пользователя MySQL с одним правом чтения:

```sql
CREATE USER 'warehouse_demo'@'localhost' IDENTIFIED BY 'ДРУГОЙ_СЛОЖНЫЙ_ПАРОЛЬ';
GRANT SELECT ON warehouse_course.* TO 'warehouse_demo'@'localhost';
```

3. В PowerShell задайте параметры для серверного процесса:

```powershell
$env:WAREHOUSE_DB_URL='jdbc:mysql://localhost:3306/warehouse_course?useUnicode=true&characterEncoding=utf8'
$env:WAREHOUSE_DB_USER='warehouse_app'
$env:WAREHOUSE_DB_PASSWORD='пароль_пользователя_БД'
$env:WAREHOUSE_ADMIN_PASSWORD='отдельный_пароль_admin_не_короче_12'
```

Пароль `WAREHOUSE_ADMIN_PASSWORD` используется только при создании первого пользователя программы. Не записывайте реальные пароли в репозиторий.

Локальные `mysql-portable`, `mysql-data` и `mysql-test-*` использовались для проверки. Их `root` был создан без пароля и они **не входят** в исходный архив; не копируйте их в рабочую установку. На рабочем компьютере устанавливайте MySQL штатно, задавайте пароль администратора БД и применяйте схему отдельно.

## Сборка и процессы

```powershell
.\build.ps1
.\run-server.ps1
```

В другом окне PowerShell:

```powershell
.\run-client.ps1
```

Для демо используйте `run-demo-server.ps1`, `WAREHOUSE_DB_USER=warehouse_demo`, пароль этого пользователя в `WAREHOUSE_DB_PASSWORD`, а также отдельный `WAREHOUSE_DEMO_PASSWORD` (от 12 символов). В демо-клиенте логин `demo`; пароль — значение `WAREHOUSE_DEMO_PASSWORD`. Не запускайте одновременно полный и демо-сервер на одном порту.

Сервер по умолчанию слушает `127.0.0.1:7654`. Порт меняется через `WAREHOUSE_PORT`, адрес — через `WAREHOUSE_BIND_HOST`. Клиент запоминает только адрес и порт, пароль не сохраняет. Для запуска на разных компьютерах задайте серверу сетевой адрес и разрешите порт в брандмауэре. Текущий протокол не использует TLS, поэтому применяйте его только в доверенной локальной сети до добавления защищённого транспорта.

`build.ps1` создаёт **раздельные** `build/warehouse-client.jar`, `build/warehouse-server.jar` и `build/warehouse-demo-server.jar`. Клиентский JAR содержит только `client` и `common`; демо-серверный — только `serverdemo` и `common`. В `dist/WarehouseJavaClient` и `dist/WarehouseJavaDemo` созданы переносимые Windows app-image с включённой Java-средой; для их сборки служит `jpackage` из JDK 21. Запускайте EXE внутри соответствующей папки, сохраняя соседнюю папку `runtime`.

Клиентский JAR дополнительно компилируется с `--release 8` (байткод 52) и может запускаться установленной Java 8 через `run-client-win7.cmd` или `run-demo-win7.cmd`. Серверный JAR компилируется Java 21 (байткод 65) и должен работать на поддерживаемом серверном компьютере. Образы `jpackage` включают Java 21 и **не проверены на Windows 7**. Запуск Java 8-клиента на Windows 7 тоже требует проверки на реальной системе.

Проверка кода без БД: `.\test.ps1` (для части совместимости нужен Java 8 Runtime; при другом расположении задайте `JAVA8_HOME`). Интеграционный план с MySQL — в `docs/TEST_PLAN.md`.

## Проверка

Скомпилируйте все исходники `build.ps1`. Затем проверьте вход, создание черновика, проведение, изменение остатка, отказ от расхода сверх доступного остатка, отмену черновика, разные роли и параллельные запросы. Автоматический сквозной тест с MySQL указан в `PROGRESS.md`, когда будет выполнен.
