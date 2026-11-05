@echo off
cd /d "%~dp0"
where java >nul 2>nul
if errorlevel 1 (
  echo Fifth Tide needs Java 17 or newer. Install Java, then open this launcher again.
  pause
  exit /b 1
)
if not exist fifth-tide.jar (
  echo Build the game first with: python tools/build.py
  pause
  exit /b 1
)
java -Xmx1G -jar fifth-tide.jar %*
if errorlevel 1 pause
