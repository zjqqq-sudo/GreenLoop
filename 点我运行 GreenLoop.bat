@echo off
setlocal EnableDelayedExpansion
cd /d "%~dp0"

set "INNER="
for /d %%D in ("%~dp004_*") do for %%F in ("%%~fD\*.bat") do if not defined INNER set "INNER=%%~fF"

if not defined INNER goto :missing
call "!INNER!"
exit /b 0

:missing
echo.
echo  [GreenLoop] Launcher not found.
echo  Please unzip the whole package and keep all folders together,
echo  then run this file again.
echo.
pause
exit /b 1
