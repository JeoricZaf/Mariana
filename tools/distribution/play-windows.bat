@echo off
setlocal
cd /d "%~dp0" || exit /b 1
"runtime\bin\java.exe" -Xmx3G -jar "mariana.jar" %*
exit /b %errorlevel%
