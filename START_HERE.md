# Запуск проекта с нуля

Ниже описан запуск полной версии на одном компьютере. Сервер Java и MySQL работают на этом же компьютере, клиент подключается к ним через `127.0.0.1`.

## 1. Установите MySQL

Рекомендуется установить **MySQL Community Server 8.4** штатным установщиком. Во время установки запомните пароль пользователя `root` и оставьте порт `3306`.

Папка `mysql-portable` внутри проекта использовалась только для тестов. Её не нужно запускать для рабочей установки.

После установки откройте MySQL Workbench, подключитесь к локальному серверу и выполните содержимое файла:

`C:\Users\ACER\Downloads\WarehouseJavaCourse\sql\schema.sql`

В Workbench это делается так: **File → Open SQL Script → выбрать schema.sql → нажать молнию Execute**.

## 2. Создайте пользователей базы

В том же окне Workbench выполните SQL, заменив значения в кавычках на свои пароли:

```sql
CREATE USER IF NOT EXISTS 'warehouse_app'@'localhost' IDENTIFIED BY 'AppPassword_123!';
GRANT SELECT, INSERT, UPDATE, DELETE ON warehouse_course.* TO 'warehouse_app'@'localhost';

CREATE USER IF NOT EXISTS 'warehouse_demo'@'localhost' IDENTIFIED BY 'DemoPassword_123!';
GRANT SELECT ON warehouse_course.* TO 'warehouse_demo'@'localhost';

FLUSH PRIVILEGES;
```

## 3. Откройте первое окно PowerShell — сервер

Выполните:

```powershell
Set-Location 'C:\Users\ACER\Downloads\WarehouseJavaCourse'
$env:WAREHOUSE_DB_URL='jdbc:mysql://127.0.0.1:3306/warehouse_course?useUnicode=true&characterEncoding=utf8'
$env:WAREHOUSE_DB_USER='warehouse_app'
$env:WAREHOUSE_DB_PASSWORD='AppPassword_123!'
$env:WAREHOUSE_ADMIN_PASSWORD='AdminPassword_123!'
.\run-server.ps1
```

Окно не закрывайте. Нормальный результат — сообщения `MySQL доступна` и `Сервер склада слушает 127.0.0.1:7654`.

При первом запуске создаётся пользователь программы `admin` с паролем из `WAREHOUSE_ADMIN_PASSWORD`. Если пользователь `admin` уже существует, это значение больше не меняет его пароль.

## 4. Откройте второе окно PowerShell — клиент

```powershell
Set-Location 'C:\Users\ACER\Downloads\WarehouseJavaCourse'
.\run-client.ps1
```

В окне программы укажите:

- адрес сервера: `127.0.0.1`;
- порт: `7654`;
- логин: `admin`;
- пароль: значение `WAREHOUSE_ADMIN_PASSWORD`.

Нажмите **Войти**. Для обучения нажмите **Обучение**: подсказки будут появляться рядом с выделенными элементами.

## 5. Что проверить после входа

Откройте «Остатки», «Дефицит», «Аналитика» и «План закупок». Для проверки ролей создайте через администратора пользователей `CLERK` и `MANAGER`. Кладовщик создаёт черновик документа, руководитель его проводит.

В аналитике `minimum_qty` — желательный минимальный остаток на складе, а `buy_qty` — количество, которое нужно докупить, чтобы вернуться к этому уровню.

## 6. Как запустить демо

Демо требует отдельного пользователя MySQL с правом только `SELECT`. Не запускайте полный сервер и демо-сервер одновременно на одном порту.

Для обычной демонстрации используйте второй порт:

```powershell
Set-Location 'C:\Users\ACER\Downloads\WarehouseJavaCourse'
$env:WAREHOUSE_PORT='7655'
$env:WAREHOUSE_DB_URL='jdbc:mysql://127.0.0.1:3306/warehouse_course?useUnicode=true&characterEncoding=utf8'
$env:WAREHOUSE_DB_USER='warehouse_demo'
$env:WAREHOUSE_DB_PASSWORD='DemoPassword_123!'
$env:WAREHOUSE_DEMO_PASSWORD='DemoLogin_123!'
.\run-demo-server.ps1
```

Запустите `dist\WarehouseJavaDemo\WarehouseJavaDemo.exe` и укажите адрес `127.0.0.1`, порт `7655`, логин `demo` и пароль `DemoLogin_123!`. Демо только просматривает данные, не создаёт и не проводит документы.

## Если появляется ошибка

- `Не удаётся подключиться к MySQL` — MySQL Server не запущен или неверны параметры пользователя базы.
- `Access denied` — перепроверьте пароль `warehouse_app` и выполните команды `GRANT` ещё раз.
- `Connection refused` в клиенте — первое окно с `run-server.ps1` закрыто или сервер слушает другой порт.
- Окно PowerShell нельзя закрывать во время работы соответствующего сервера.
