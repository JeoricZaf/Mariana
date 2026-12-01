@echo off
setlocal
cd /d "%~dp0"
call python -c "import sys; sys.exit(sys.version_info < (3, 9))" >nul 2>&1
if not errorlevel 1 (
  call python tools\playtest.py %*
  goto done
)
call py -3 -c "import sys; sys.exit(sys.version_info < (3, 9))" >nul 2>&1
if not errorlevel 1 (
  call py -3 tools\playtest.py %*
  goto done
)
for /d %%D in ("%LOCALAPPDATA%\Programs\Python\Python3*") do (
  if exist "%%~D\python.exe" (
    "%%~D\python.exe" -c "import sys; sys.exit(sys.version_info < (3, 9))" >nul 2>&1
    if not errorlevel 1 (
      "%%~D\python.exe" tools\playtest.py %*
      goto done
    )
  )
)
if /i "%~1"=="agent" (
  echo {"ok":false,"step":0,"screen":"unavailable","skipped":[],"ui":{},"error":{"code":"python-missing","message":"Python 3.9 or newer is required"}}
  exit /b 1
)
echo Python 3.9 or newer is required. Install Python and try again.
if not defined MARIANA_PLAY_QUIET pause
exit /b 1
:done
set "play_exit=%errorlevel%"
if /i "%~1"=="agent" exit /b %play_exit%
if not "%play_exit%"=="0" (
  echo Playtest failed. Check the messages above.
  if not defined MARIANA_PLAY_QUIET pause
  exit /b %play_exit%
)
exit /b 0
