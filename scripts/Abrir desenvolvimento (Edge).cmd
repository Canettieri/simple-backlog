@echo off
cd /d "%~dp0.."
where node >nul 2>&1
if errorlevel 1 (
 echo Node.js 24 e necessario para esta etapa do desenvolvimento.
 pause
 exit /b 1
)
node backend\launch.cjs --real
if errorlevel 1 pause
