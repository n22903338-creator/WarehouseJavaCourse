@echo off
chcp 65001 >nul
cd /d "%~dp0"
for /f "tokens=5" %%P in ('netstat -ano ^| findstr ":7654" ^| findstr "LISTENING"') do taskkill /F /PID %%P >nul 2>&1
echo Starting WarehouseJavaDemo server...
echo Keep this window open while using the application.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0run-demo-server.ps1"
pause
