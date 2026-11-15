@echo off
setlocal
set "ROOT=%~dp0.."
set "PYTHON=%ROOT%\.graphify-runtime\venv\Scripts\python.exe"
if not exist "%PYTHON%" set "PYTHON=%ROOT%\.graphify-venv\Scripts\python.exe"
if not exist "%PYTHON%" (
  >&2 echo Graphify's project Python is missing. Run: python tools/graphify.py setup
  exit /b 1
)
pushd "%ROOT%" || exit /b 1
"%PYTHON%" -m graphify %*
set "RESULT=%ERRORLEVEL%"
popd
exit /b %RESULT%
