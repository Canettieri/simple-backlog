@echo off
setlocal
set "APP=%~dp0dist\SimpleBacklog-0.1.6-preview-win-x64\Simple Backlog.exe"
if not exist "%APP%" (
  echo Versao portatil nao encontrada. Compile o pacote primeiro.
  pause
  exit /b 1
)
start "" "%APP%" --demo
