@echo off
cd /d "%~dp0"
where java >nul 2>nul
if errorlevel 1 (
  echo Mariana needs Java 17 or newer. Install Java, then open this launcher again.
  pause
  exit /b 1
)
if not exist mariana.jar (
  echo Build the distribution JAR with python tools/build.py --root
  pause
  exit /b 1
)
java -Xmx3G -jar mariana.jar %*
if errorlevel 1 pause
