@echo off
setlocal
set "APP="
for /f "delims=" %%D in ('dir /b /ad /o-d "%~dp0..\dist\SimpleBacklog-*-win-x64" 2^>nul') do (
  if not defined APP if exist "%~dp0..\dist\%%D\Simple Backlog.exe" set "APP=%~dp0..\dist\%%D\Simple Backlog.exe"
)
if not defined APP (
  echo Versao portatil nao encontrada. Compile o pacote primeiro.
  pause
  exit /b 1
)
start "" "%APP%" --demo