@echo off
setlocal enabledelayedexpansion
title Fantasy Snake - web version
rem Build the web version into Release\Web\ and play it on http://127.0.0.1:8080
rem "run-web.bat build" only builds. Needs a JDK 18+ and Gradle 9.1. No Android SDK is needed.

cd /d "%~dp0" || goto :fail
if not defined JAVA_HOME if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"
if not exist "%JAVA_HOME%\bin\jwebserver.exe" (echo [ERROR] Set JAVA_HOME to a JDK 18 or newer. & goto :fail)

set "GRADLE="
if exist "gradlew.bat" set "GRADLE=%CD%\gradlew.bat"
if not defined GRADLE for /d %%d in ("%USERPROFILE%\.gradle\wrapper\dists\gradle-9.1.0-*") do for /d %%h in ("%%~d\*") do if not defined GRADLE if exist "%%~h\gradle-9.1.0\bin\gradle.bat" set "GRADLE=%%~h\gradle-9.1.0\bin\gradle.bat"
if not defined GRADLE for /f "delims=" %%g in ('where gradle.bat 2^>nul') do if not defined GRADLE set "GRADLE=%%g"
if not defined GRADLE (echo [ERROR] Gradle was not found. Install Gradle 9.1 and add it to PATH. & goto :fail)

rem Java needs a short folder for its local sockets, otherwise "Unable to establish loopback connection"
if not exist "%USERPROFILE%\.gradle\sock" mkdir "%USERPROFILE%\.gradle\sock"
if not defined JAVA_TOOL_OPTIONS set "JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir="%USERPROFILE%\.gradle\sock""

echo Building the web version...
call "%GRADLE%" -p "%CD%\web" site --console=plain -q
if errorlevel 1 goto :fail
echo Saved to %CD%\Release\Web
if /i "%~1"=="build" goto :done

echo Open http://127.0.0.1:8080  -  press Ctrl+C to stop.
start "" http://127.0.0.1:8080
"%JAVA_HOME%\bin\jwebserver.exe" -b 127.0.0.1 -p 8080 -d "%CD%\Release\Web"
if errorlevel 1 goto :fail

:done
exit /b 0

:fail
echo.
echo [FAILED] See the messages above.
pause
exit /b 1
