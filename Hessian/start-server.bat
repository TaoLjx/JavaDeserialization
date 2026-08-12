@echo off
echo ============================================
echo   Hessian 订单服务 - 启动脚本 (Windows)
echo ============================================
echo.
call mvn compile -q
if %ERRORLEVEL% NEQ 0 (
    echo [ERROR] 编译失败！
    pause
    exit /b 1
)
echo [OK] 编译成功，正在启动服务...
echo.
call mvn exec:java -Dexec.mainClass="org.example.server.HessianServer"
pause
