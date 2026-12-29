@echo off
REM ============================================================
REM  I.M.S. - Industrial Manufacturing Suite (web app launcher)
REM  Default: starts the Java API (:8080) + web frontend (:5500)
REM           and opens the browser. Works fully offline/local.
REM  Usage:
REM    IMS.bat              web app (official front-end)
REM    IMS.bat --desktop    legacy Swing desktop UI
REM    IMS.bat --api        API only, no browser
REM ============================================================
set "ROOT=%~dp0"

if "%~1"=="--desktop" (
  start "" "%ROOT%IMS\IMS.exe"
  goto :eof
)
if "%~1"=="--api" (
  start "" "%ROOT%IMS\IMS.exe" --api=8080
  goto :eof
)

REM --- Web app mode (default) ---
REM Backend API + Swing shell. The Java app always opens its desktop login
REM window (even with --api), so start it minimized: the web UI is the
REM official interface, the desktop window just keeps the API alive.
start "IMS Backend" /min "%ROOT%IMS\IMS.exe" --api=8080

REM Frontend static server. Requires Python 3 (python.org). If the port is
REM already serving I.M.S., python exits immediately and the browser reuses it.
start "IMS Frontend" /min python -m http.server 5500 --directory "%ROOT%frontend"

REM Give both servers a moment to come up, then open the browser.
REM (ping-as-sleep: `timeout` fails when stdin is redirected)
ping -n 5 127.0.0.1 >nul
start "" "http://localhost:5500"
goto :eof
