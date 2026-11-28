@echo off
chcp 65001 >nul
cd /d "%~dp0"
where javac >nul 2>nul
if errorlevel 1 (
  echo [錯誤] 找不到 JDK（javac）。請改用 VS Code 執行，見 README。
  pause
  exit /b
)

if not exist bin mkdir bin
javac -encoding UTF-8 -d bin src\main\java\ticket\*.java || (pause & exit /b)
java -cp bin ticket.Main
pause
