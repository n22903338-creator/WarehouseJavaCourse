# Инструкция заказчику: установка и импорт демонстрационной базы

## Что скачать

1. MySQL Community Server для Windows (MSI Installer): <https://dev.mysql.com/downloads/mysql/8.4.html?os=3>
2. MySQL Workbench для Windows: <https://dev.mysql.com/downloads/workbench/>
3. Для запуска Java-сервера — Eclipse Temurin JDK 21: <https://adoptium.net/temurin/releases/?version=21>
4. Архив приложения `WarehouseJavaClient.zip` и файл базы `database/warehouse_course_demo.sql` из поставки проекта.

## Установка MySQL

В установщике выберите MySQL Server и MySQL Workbench. Для сервера оставьте порт `3306`, имя службы `MySQL84` и задайте пароль root. Пароль сохраните.

## Импорт готовой базы в Workbench

1. Запустите MySQL Workbench и создайте подключение `localhost`, порт `3306`, пользователь `root`.
2. Откройте `File → Open SQL Script` и выберите `warehouse_course_demo.sql`.
3. Нажмите кнопку с молнией «Execute». Скрипт создаст схему `warehouse_course`, таблицы и демонстрационные записи.
4. Выполните отдельным запросом создание технического пользователя приложения:

```sql
CREATE USER IF NOT EXISTS 'warehouse_app'@'localhost' IDENTIFIED BY 'AppPassword_123!';
GRANT SELECT, INSERT, UPDATE, DELETE ON warehouse_course.* TO 'warehouse_app'@'localhost';
FLUSH PRIVILEGES;
```

## Запуск

Сначала запустите `run-server.ps1` (или серверный JAR с параметрами из `BUILD.md`), затем дважды щёлкните `WarehouseJavaClient.exe`. В окне клиента укажите `127.0.0.1`, порт `7654`, логин `admin` и пароль администратора, заданный при подготовке базы/сервера.

Для демонстрационной базы в комплекте используется тестовый пароль администратора `AdminPassword_123!`; его рекомендуется заменить перед передачей рабочей версии.

## Проверка результата

После входа откройте «Остатки», «Аналитика», «Документы» и «Товары». В «Документах» выделите строку и нажмите «Подробнее о документе». На страницах таблиц доступны кнопки экспорта Excel, Word и PDF.
