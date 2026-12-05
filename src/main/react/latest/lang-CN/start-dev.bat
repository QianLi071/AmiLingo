@echo off
chcp 65001 >nul
setlocal

REM 定位仓库根目录（本脚本位于 src\main\react\latest\lang-CN 下，向上 5 级到仓库根）
pushd "%~dp0..\..\..\..\.."
set "ROOT=%CD%"
popd

echo ================================================
echo   AmiLingo Lang 开发环境一键启动（dev / H2）
echo ================================================
echo.
echo 前置要求：已安装 Python / Node / JDK 21+（llama.cpp 与模型已内置在仓库）。
echo.

echo [1/4] 启动模型服务 llama-server（8081 对话 + 8082 向量）...
start "llama-8081-对话" "%ROOT%\src\main\python\OfflineAssistant\backend\scripts\start_llama.bat"
start "llama-8082-向量" "%ROOT%\src\main\python\OfflineAssistant\backend\scripts\start_embed.bat"

echo [2/4] 启动 Python FastAPI（8000）...
start "Python-FastAPI-8000" cmd /k "cd /d %ROOT%\src\main\python\OfflineAssistant && python main.py"

echo [3/4] 启动 Java 后端（8080，dev/H2，无需 MySQL）...
start "Java-Backend-8080" cmd /k "cd /d %ROOT% && set SPRING_PROFILES_ACTIVE=dev&& mvnw.cmd spring-boot:run"

echo [4/4] 启动 React 前端（3000）...
start "React-Frontend-3000" cmd /k "cd /d %ROOT%\src\main\react\latest\lang-CN && npm start"

echo.
echo 启动完成，各服务在独立窗口运行，首次加载约 1-3 分钟。
echo   前端  http://localhost:3000
echo   后端  http://localhost:8080
echo   网关  http://localhost:8000
echo.
echo 关闭对应窗口 = 停止对应服务。
echo.
pause
endlocal
