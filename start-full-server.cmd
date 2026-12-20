@echo off
chcp 65001 >nul
cd /d "%~dp0"
for /f "tokens=5" %%P in ('netstat -ano ^| findstr ":7654" ^| findstr "LISTENING"') do taskkill /F /PID %%P >nul 2>&1
set "WAREHOUSE_DB_URL=jdbc:mysql://127.0.0.1:3306/warehouse_course?useUnicode=true&characterEncoding=utf8"
set "WAREHOUSE_DB_USER=warehouse_app"
set "WAREHOUSE_DB_PASSWORD=AppPassword_123!"
set "WAREHOUSE_ADMIN_PASSWORD=AdminPassword_123!"
echo Starting full WarehouseJava server...
echo Keep this window open while using WarehouseJavaClient.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0run-server.ps1"
pause
