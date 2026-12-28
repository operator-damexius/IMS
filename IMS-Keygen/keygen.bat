@echo off
REM I.M.S Seller Keygen - KEEP PRIVATE, never ship to buyers
REM Double-click = opens window. keygen.bat HWID = prints key.
set JAVA=C:\Users\Access\buildtools\jdk-17.0.20.1+1\bin\java.exe
if not exist "%JAVA%" (
  set JAVA=%JAVA_HOME%\bin\java.exe
)
if not exist "%JAVA%" set JAVA=java
"%JAVA%" -version >nul 2>&1
if errorlevel 1 (
  echo [ERROR] No Java found. Install Java 17+ or set JAVA_HOME.
  pause
  exit /b 1
)
if "%~1"=="" (
  start "I.M.S Seller Keygen" "%JAVA%" -jar "%~dp0keygen.jar"
) else (
  "%JAVA%" -jar "%~dp0keygen.jar" %1
  if errorlevel 1 pause
)
