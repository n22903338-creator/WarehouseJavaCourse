@echo off
setlocal
set "ROOT=%~dp0"
if defined JAVA_HOME (
  "%JAVA_HOME%\bin\javaw.exe" -cp "%ROOT%build\warehouse-client.jar" by.bsuir.warehouse.client.ClientMain
) else (
  javaw.exe -cp "%ROOT%build\warehouse-client.jar" by.bsuir.warehouse.client.ClientMain
)
