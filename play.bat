@echo off
setlocal
cd /d "%~dp0"
call python -c "import sys; sys.exit(sys.version_info < (3, 9))" >nul 2>&1
if not errorlevel 1 (
  call python tools\playtest.py
  goto done
)
call py -3 -c "import sys; sys.exit(sys.version_info < (3, 9))" >nul 2>&1
if not errorlevel 1 (
  call py -3 tools\playtest.py
  goto done
)
for /d %%D in ("%LOCALAPPDATA%\Programs\Python\Python3*") do (
  if exist "%%~D\python.exe" (
    "%%~D\python.exe" -c "import sys; sys.exit(sys.version_info < (3, 9))" >nul 2>&1
    if not errorlevel 1 (
      "%%~D\python.exe" tools\playtest.py
      goto done
    )
  )
)
echo Python 3.9 or newer is required. Install Python and try again.
pause
exit /b 1
:done
if errorlevel 1 (
  echo Playtest failed. Check the messages above.
  pause
  exit /b 1
)
exit /b 0
