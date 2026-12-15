@echo off
cd /d "%~dp0"
netstat -ano | findstr /R /C:":8080 .*LISTENING" >nul
if not errorlevel 1 (
  echo Server is already running on port 8080, opening the site.
  start "" http://localhost:8080
  exit /b 0
)
where javac >nul 2>nul
if errorlevel 1 (
  echo JDK not found. Install JDK 17 or newer and try again.
  pause
  exit /b 1
)
if not exist out mkdir out
javac -d out -sourcepath src src\campus\api\Server.java
if errorlevel 1 (
  pause
  exit /b 1
)
start "" http://localhost:8080
java -cp out campus.api.Server 8080
pause
