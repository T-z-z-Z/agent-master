@echo off
setlocal EnableExtensions
title chengming-med stop

rem =====================================================================
rem  chengming-med stopper
rem  Usage:
rem    stop.bat            stop backend (8080) and frontend (5173)
rem    stop.bat /dry       only show which processes would be stopped
rem                        (dry / --dry also accepted for Git Bash)
rem  MySQL is intentionally left running.
rem =====================================================================

set "DRY=0"
if /i "%~1"=="/dry" set "DRY=1"
if /i "%~1"=="--dry" set "DRY=1"
if /i "%~1"=="dry" set "DRY=1"

echo ==================================================
echo   chengming-med - stopping services
echo ==================================================
echo.

set "STOPPED=0"
set "FOUND=0"
call :stop_port 8080 backend
call :stop_port 5173 frontend

if "%FOUND%"=="0" (
  echo [SKIP] No service found on 8080 or 5173.
)
if "%DRY%"=="1" if "%FOUND%"=="1" (
  echo [DRY] No process was stopped.
)

echo.
echo MySQL was left running.
echo.
endlocal
exit /b 0

rem ----- helpers ------------------------------------------------------
:stop_port
set "PORT=%~1"
set "NAME=%~2"
set "PIDS="
for /f "tokens=5" %%P in ('netstat -ano ^| findstr /C:":%PORT% " ^| findstr /C:"LISTENING"') do set "PIDS=%%P"
if not defined PIDS (
  echo [SKIP] %NAME% is not running on port %PORT%.
  exit /b 0
)
echo [FOUND] %NAME% on port %PORT% ^(PID %PIDS%^)
set "FOUND=1"
if "%DRY%"=="1" (
  echo [DRY] would stop PID %PIDS%.
  exit /b 0
)
taskkill /PID %PIDS% /F >nul 2>&1
if errorlevel 1 (
  echo [WARN] Could not stop PID %PIDS%. Run as administrator if needed.
) else (
  echo [OK] %NAME% stopped.
  set "STOPPED=1"
)
exit /b 0
