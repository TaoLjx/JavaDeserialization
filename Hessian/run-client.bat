@echo off
echo ============================================
echo   正常业务客户端 (Windows)
echo ============================================
call mvn compile -q exec:java -Dexec.mainClass="org.example.client.NormalClient"
pause
