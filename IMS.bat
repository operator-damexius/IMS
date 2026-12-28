@echo off
REM I.M.S - Industrial Manufacturing Suite - Portable Launcher
REM Usage: IMS.bat [--api] [--api=8080]  (starts REST API on localhost:8080 alongside Swing UI)
set "ROOT=%~dp0"
if "%~1"=="--api" start "" "%ROOT%IMS\IMS.exe" --api=8080 & goto :eof
echo %* | findstr /C:"--api" >nul && start "" "%ROOT%IMS\IMS.exe" %* & goto :eof
start "" "%ROOT%IMS\IMS.exe"
