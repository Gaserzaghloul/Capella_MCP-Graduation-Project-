@echo off
title Capella MCP Setup
color 0B

echo.
echo  ==========================================
echo   Capella MCP -- Setup Launcher
echo  ==========================================
echo.

:: Try to find Python 3.10+ on the system
:search_start
set PYTHON_CMD=

:: Check if 'python' resolves and has tkinter
python -c "import tkinter" >nul 2>&1
if %errorlevel% == 0 (
    for /f "tokens=2" %%v in ('python --version 2^>^&1') do set PYVER=%%v
    echo [OK] Found Python with GUI support: %PYVER%
    set PYTHON_CMD=python
    goto :run
)

:: Try 'python3'
python3 -c "import tkinter" >nul 2>&1
if %errorlevel% == 0 (
    for /f "tokens=2" %%v in ('python3 --version 2^>^&1') do set PYVER=%%v
    echo [OK] Found Python with GUI support: %PYVER%
    set PYTHON_CMD=python3
    goto :run
)

:: Try common install locations
for %%P in (
    "C:\Python312\python.exe"
    "C:\Python311\python.exe"
    "C:\Python310\python.exe"
    "%LOCALAPPDATA%\Programs\Python\Python312\python.exe"
    "%LOCALAPPDATA%\Programs\Python\Python311\python.exe"
    "%LOCALAPPDATA%\Programs\Python\Python310\python.exe"
) do (
    if exist %%P (
        %%P -c "import tkinter" >nul 2>&1
        if not errorlevel 1 (
            echo [OK] Found Python with GUI support at %%P
            set PYTHON_CMD=%%P
            goto :run
        )
    )
)

echo.
if "%DOWNLOAD_ATTEMPTED%"=="1" (
    echo  [ERROR] Automatic Python installation failed.
    echo  The environment might be corrupted. Please install Python manually:
    echo  https://www.python.org/downloads/
    pause
    exit /b 1
)
set DOWNLOAD_ATTEMPTED=1

echo  [!] Python was not found on this system (or is missing GUI support).
echo  [i] Automatically downloading and installing Python 3.11...
echo  (This may take 1-2 minutes depending on your internet connection)
echo.

:: Download python 3.11.8 installer using Windows built-in curl
curl -# -o "%TEMP%\python_installer.exe" "https://www.python.org/ftp/python/3.11.8/python-3.11.8-amd64.exe"

if not exist "%TEMP%\python_installer.exe" (
    echo  [ERROR] Download failed. Please check your internet connection.
    pause
    exit /b 1
)

echo  [i] Installing Python silently (with GUI support)...
start /wait "" "%TEMP%\python_installer.exe" /quiet InstallAllUsers=0 PrependPath=1 Include_test=0 Include_doc=0 Include_tcltk=1
echo  [OK] Installation complete!
echo.

:: Delete installer
del "%TEMP%\python_installer.exe" /q

:: ---------------------------------------------------------
:: Restart the search loop from the top to detect the newly 
:: installed Python executable and launch the GUI setup.
:: ---------------------------------------------------------
goto :search_start

:run
echo.
echo  Starting Capella MCP Setup GUI...
echo  (The window will appear in a moment)
echo.

:: Run the .pyw file (no console window for the GUI itself)
%PYTHON_CMD% "%~dp0Setup_Capella_MCP.pyw"

if %errorlevel% neq 0 (
    echo.
    echo  [ERROR] Setup tool crashed. Trying with visible console for debugging...
    %PYTHON_CMD% "%~dp0Setup_Capella_MCP.pyw"
    pause
)
