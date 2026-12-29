@echo off
REM DAMEX POS - Run 1.6.0 (portable, no install)
REM Checks data dir and launches DAMEXPOS.exe
set "ROOT=%~dp0.."
set "DATA=%ROOT%\..\DAMEX_POS_Portable\data"
if not exist "%DATA%\pos_erp.db" echo [WARN] DB not found at %DATA%
if exist "D:\DAMEX_POS_Portable\DAMEXPOS\DAMEXPOS.exe" (
  start "" "D:\DAMEX_POS_Portable\DAMEXPOS\DAMEXPOS.exe"
  echo Launched DAMEX_POS_Portable\DAMEXPOS\DAMEXPOS.exe
) else if exist "D:\portable-pos\target\portable-pos-erp-1.6.0.jar" (
  java -jar "D:\portable-pos\target\portable-pos-erp-1.6.0.jar"
) else (
  echo No exe/jar found
  pause
)
