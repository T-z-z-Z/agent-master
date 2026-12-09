@echo off
setlocal EnableExtensions

rem =====================================================================
rem  chengming-med launcher
rem  Usage:
rem    start.bat                 start backend + frontend, open browser
rem    start.bat /nobrowser      start services without opening the browser
rem                              (nobrowser / --nobrowser also accepted)
rem  Services run in their own console windows; close them to stop.
rem =====================================================================

title chengming-med launcher
set "ROOT=%~dp0"
cd /d "%ROOT%"
set "NOBROWSER="
if /i "%~1"=="/nobrowser" set "NOBROWSER=1"
if /i "%~1"=="--nobrowser" set "NOBROWSER=1"
if /i "%~1"=="nobrowser" set "NOBROWSER=1"

echo ==================================================
echo   chengming-med - starting services
echo   project: %ROOT%
echo ==================================================
echo.

rem ----- prerequisites ------------------------------------------------
if not exist "%ROOT%backend\mvnw.cmd" (
  echo [ERROR] backend\mvnw.cmd not found. Run this script from the project root.
  goto :fail
)
where java >nul 2>&1
if errorlevel 1 (
  echo [ERROR] Java not found in PATH ^(JDK 23 required^).
  goto :fail
)
where node >nul 2>&1
if errorlevel 1 (
  echo [ERROR] Node.js not found in PATH.
  goto :fail
)
where npm >nul 2>&1
if errorlevel 1 (
  echo [ERROR] npm not found in PATH.
  goto :fail
)

call :port_open 3306
if errorlevel 1 (
  echo [WARN] MySQL is not listening on port 3306.
  echo        Start the MySQL service first, otherwise the backend will fail.
  echo.
)

if not exist "%ROOT%backend\.env" (
  if exist "%ROOT%backend\.env.example" (
    copy "%ROOT%backend\.env.example" "%ROOT%backend\.env" >nul
    echo [INFO] backend\.env created from .env.example - check the DB credentials.
  )
)

if not exist "%ROOT%frontend\node_modules" (
  echo [INFO] Frontend dependencies missing, running npm install first...
  pushd "%ROOT%frontend"
  call npm install
  if errorlevel 1 (
    popd
    echo [ERROR] npm install failed.
    goto :fail
  )
  popd
)

rem ----- backend ------------------------------------------------------
call :port_open 8080
if errorlevel 1 (
  echo [START] backend  - http://127.0.0.1:8080
  start "chengming-med backend" /D "%ROOT%backend" cmd /k mvnw.cmd spring-boot:run
) else (
  echo [SKIP]  backend already listening on 8080.
)

rem ----- frontend -----------------------------------------------------
call :port_open 5173
if errorlevel 1 (
  echo [START] frontend - http://127.0.0.1:5173
  start "chengming-med frontend" /D "%ROOT%frontend" cmd /k npm run dev
) else (
  echo [SKIP]  frontend already listening on 5173.
)

rem ----- wait for backend health --------------------------------------
if defined NOBROWSER goto :done

echo.
echo Waiting for the backend health check...
set /a TRIES=0
:wait_backend
curl -s -o nul --max-time 2 http://127.0.0.1:8080/api/health >nul 2>&1
if not errorlevel 1 goto :open_browser
set /a TRIES+=1
if %TRIES% geq 45 (
  echo [WARN] Backend not healthy after 90s, check the backend window.
  goto :done
)
timeout /t 2 /nobreak >nul
goto :wait_backend

:open_browser
echo [OK] Backend is healthy, opening browser...
start "" "http://127.0.0.1:5173"
goto :done

:done
echo.
echo Demo accounts ^(password: demo1234^):
echo   patient@demo   doctor@demo   admin@demo   content@demo
echo Close the two service windows or run stop.bat to stop the services.
echo.
endlocal
exit /b 0

:fail
echo.
pause
endlocal
exit /b 1

rem ----- helpers ------------------------------------------------------
:port_open
rem Returns errorlevel 0 when the given TCP port is LISTENING.
netstat -ano | findstr /C:":%~1 " | findstr /C:"LISTENING" >nul 2>&1
exit /b %errorlevel%
