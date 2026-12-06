@echo off
setlocal EnableExtensions
cd /d "%~dp0.."
set "BASE_DIR=%CD%"
set "SOURCE_JAR=%BASE_DIR%\backend\target\multicore-backend-1.0.0.jar"
set "RUN_DIR=%BASE_DIR%\data\backend-runtime"

if not exist "%SOURCE_JAR%" (
    echo JAR do backend nao encontrado. Execute mvn package. 1>&2
    exit /b 1
)
if not exist "%RUN_DIR%" mkdir "%RUN_DIR%"
if errorlevel 1 exit /b 1

set "RUN_JAR=%RUN_DIR%\multicore-backend-%RANDOM%-%RANDOM%.jar"
copy /b "%SOURCE_JAR%" "%RUN_JAR%" >nul
if errorlevel 1 exit /b 1

"C:\Users\miran\.jdks\ms-21.0.10\bin\java.exe" -Dfile.encoding=UTF-8 -Dsun.jnu.encoding=UTF-8 -jar "%RUN_JAR%" > "%BASE_DIR%\backend_run.log" 2>&1
set "EXIT_CODE=%ERRORLEVEL%"
del /q "%RUN_JAR%"
exit /b %EXIT_CODE%
