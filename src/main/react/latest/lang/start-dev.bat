@echo off
chcp 65001 >nul
setlocal

REM Locate the repo root (this script lives under src\main\react\latest\lang, go up 5 levels to the repo root)
pushd "%~dp0..\..\..\..\.."
set "ROOT=%CD%"
popd

echo ================================================
echo   AmiLingo Lang dev environment one-click startup (dev / H2)
echo ================================================
echo.
echo Prerequisites: Python / Node / JDK 21+ installed (llama.cpp and models are bundled in the repo).
echo.

echo [1/4] Starting model service llama-server (8081 chat + 8082 embedding)...
start "llama-8081-chat" "%ROOT%\src\main\python\OfflineAssistant\backend\scripts\start_llama.bat"
start "llama-8082-embed" "%ROOT%\src\main\python\OfflineAssistant\backend\scripts\start_embed.bat"

echo [2/4] Starting Python FastAPI (8000)...
start "Python-FastAPI-8000" cmd /k "cd /d %ROOT%\src\main\python\OfflineAssistant && python main.py"

echo [3/4] Starting Java backend (8080, dev/H2, no MySQL needed)...
start "Java-Backend-8080" cmd /k "cd /d %ROOT% && set SPRING_PROFILES_ACTIVE=dev&& mvnw.cmd spring-boot:run"

echo [4/4] Starting React frontend (3000)...
start "React-Frontend-3000" cmd /k "cd /d %ROOT%\src\main\react\latest\lang && npm start"

echo.
echo Startup complete. Each service runs in its own window. First load takes about 1-3 minutes.
echo   Frontend  http://localhost:3000
echo   Backend   http://localhost:8080
echo   Gateway   http://localhost:8000
echo.
echo Close the corresponding window = stop the corresponding service.
echo.
pause
endlocal
