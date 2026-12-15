@echo off
cd /d "%~dp0"
where javac >nul 2>nul
if errorlevel 1 (
  echo JDK not found. Install JDK 17 or newer and try again.
  pause
  exit /b 1
)
if not exist out mkdir out
javac -d out -sourcepath src src\campus\demo\PatternScenarios.java
if errorlevel 1 (
  pause
  exit /b 1
)
java -cp out campus.demo.PatternScenarios
echo.
pause
