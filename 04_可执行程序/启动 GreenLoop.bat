@echo off
setlocal EnableDelayedExpansion
cd /d "%~dp0"

set "JAR=%~dp0GreenLoop-1.0.0.jar"
if not exist "%JAR%" goto :nojar

set "FOUND="
call :probe "%GREENLOOP_JAVA%"
call :probe "%~dp0jre\bin\javaw.exe"
call :probe "%JAVA_HOME%\bin\javaw.exe"
call :probe "D:\me\APP\bin\javaw.exe"
for /d %%D in ("C:\Program Files\Java\*") do call :probe "%%~fD\bin\javaw.exe"
for /d %%D in ("C:\Program Files (x86)\Java\*") do call :probe "%%~fD\bin\javaw.exe"
for /d %%D in ("C:\Program Files\Eclipse Adoptium\*") do call :probe "%%~fD\bin\javaw.exe"
for /d %%D in ("C:\Program Files\Microsoft\*") do call :probe "%%~fD\bin\javaw.exe"
for /d %%D in ("C:\Program Files\Amazon Corretto\*") do call :probe "%%~fD\bin\javaw.exe"
for /d %%D in ("C:\Program Files\BellSoft\*") do call :probe "%%~fD\bin\javaw.exe"
for /d %%D in ("C:\Program Files\Zulu\*") do call :probe "%%~fD\bin\javaw.exe"
for /d %%D in ("C:\Program Files\Semeru\*") do call :probe "%%~fD\bin\javaw.exe"
for /f "delims=" %%I in ('where javaw 2^>nul') do call :probe "%%I"

if defined FOUND goto :launch
goto :nojava

:probe
if defined FOUND exit /b 0
set "C=%~1"
if "%C%"=="" exit /b 0
if not exist "%C%" exit /b 0
set "REL=%~dp1..\release"
if not exist "%REL%" exit /b 0
set "JV="
for /f "tokens=2 delims==" %%r in ('findstr /b /c:"JAVA_VERSION=" "%REL%"') do set "JV=%%~r"
if not defined JV exit /b 0
set "MAJ="
for /f "tokens=1,2 delims=." %%a in ("!JV!") do (
  if "%%a"=="1" (set "MAJ=%%b") else (set "MAJ=%%a")
)
if not defined MAJ exit /b 0
if %MAJ% LSS 11 exit /b 0
set "FOUND=%C%"
exit /b 0

:launch
echo [GreenLoop] Java: !FOUND!
echo [GreenLoop] Starting, please wait ...
start "" "!FOUND!" -Xmx512m -jar "%JAR%"
exit /b 0

:nojava
echo.
echo  [GreenLoop] Java 11+ not found. Cannot start.
echo.
echo  Your machine may only have Java 8, or only a JRE instead of a JDK.
echo  (This program needs JDK 11 or newer to run.)
echo.
echo  How to fix:
echo    1. Install JDK 17 or 21 (Adoptium Temurin or Microsoft OpenJDK),
echo       keep "Add to PATH" checked, then run this file again.
echo    2. If a JDK 11+ is already installed somewhere else, start it like this:
echo         set GREENLOOP_JAVA=D:\your-jdk\bin\javaw.exe
echo         "start GreenLoop.bat"
echo.
echo  Download: https://adoptium.net/temurin/releases/?version=21
echo.
pause
exit /b 1

:nojar
echo.
echo  [GreenLoop] GreenLoop-1.0.0.jar not found.
echo  Keep this file and the jar in the same folder.
echo.
pause
exit /b 1
