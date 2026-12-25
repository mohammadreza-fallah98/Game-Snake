@echo off
setlocal enabledelayedexpansion
title Fantasy Snake - build and install Android
rem Build the APK into Release\APK\ and, if a phone is connected with USB debugging, install and start it.
rem The version is versionName in app\build.gradle.kts. Needs a JDK 17+, Gradle 9.1 and the Android SDK.
rem The APK is signed with the debug key: it is for testing, not for publishing.

set "PACKAGE=com.fantasy.snake"
set "NAME=fantasy-snake"
cd /d "%~dp0" || goto :fail
set "OUT=%CD%\Release\APK"
if not exist "%OUT%" mkdir "%OUT%"

set "VERSION="
for /f "delims=" %%v in ('powershell -NoProfile -Command "$m = Select-String -Path app\build.gradle.kts -Pattern 'versionName\s*=\s*.([0-9][0-9.]*)' | Select-Object -First 1; if ($m) { $m.Matches[0].Groups[1].Value }"') do set "VERSION=%%v"
if not defined VERSION (echo [ERROR] versionName was not found in app\build.gradle.kts & goto :fail)

set "SDK="
for /f "delims=" %%s in ('powershell -NoProfile -ExecutionPolicy Bypass -File tools\android\find_sdk.ps1') do set "SDK=%%s"
if not defined SDK (echo [ERROR] Android SDK not found. Set ANDROID_HOME to its folder. & goto :fail)
set "ANDROID_HOME=%SDK%"

if not defined JAVA_HOME if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"

rem ---- Gradle: the project wrapper if there is one, else the tested 9.1.0 from the cache, else PATH
set "GRADLE="
if exist "gradlew.bat" set "GRADLE=%CD%\gradlew.bat"
if not defined GRADLE for /d %%d in ("%USERPROFILE%\.gradle\wrapper\dists\gradle-9.1.0-*") do for /d %%h in ("%%~d\*") do if not defined GRADLE if exist "%%~h\gradle-9.1.0\bin\gradle.bat" set "GRADLE=%%~h\gradle-9.1.0\bin\gradle.bat"
if not defined GRADLE for /f "delims=" %%g in ('where gradle.bat 2^>nul') do if not defined GRADLE set "GRADLE=%%g"
if not defined GRADLE (echo [ERROR] Gradle was not found. Install Gradle 9.1 and add it to PATH. & goto :fail)

rem Java needs a short folder for its local sockets, otherwise "Unable to establish loopback connection"
if not exist "%USERPROFILE%\.gradle\sock" mkdir "%USERPROFILE%\.gradle\sock"
if not defined JAVA_TOOL_OPTIONS set "JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir="%USERPROFILE%\.gradle\sock""

echo Building the debug APK, version %VERSION%...
call "%GRADLE%" -I "%CD%\tools\gradle\mirror.init.gradle" :app:assembleDebug --console=plain -q
if errorlevel 1 goto :fail

for /f %%a in ('powershell -NoProfile -Command "Get-Date -Format yyyyMMdd-HHmm"') do set "STAMP=%%a"
set "SAVED=%NAME%-debug-%STAMP%-%VERSION%.apk"
copy /y "app\build\outputs\apk\debug\app-debug.apk" "%OUT%\%SAVED%" >nul || goto :fail
echo Saved to %OUT%\%SAVED%

set "ADB=%SDK%\platform-tools\adb.exe"
"%ADB%" start-server >nul 2>&1
"%ADB%" devices | findstr /C:"unauthorized" >nul && echo Accept the "Allow USB debugging" message on the phone, then run this file again.
"%ADB%" devices | findstr /R /C:"device$" >nul || (echo No phone connected: the APK was built but not installed. & goto :done)

echo Installing on the phone...
"%ADB%" install -r "%OUT%\%SAVED%"
if errorlevel 1 (
  echo If the message above says INSTALL_FAILED_UPDATE_INCOMPATIBLE, remove the old game first:
  echo   adb uninstall %PACKAGE%
  goto :fail
)
"%ADB%" shell monkey -p %PACKAGE% -c android.intent.category.LAUNCHER 1 >nul 2>&1
echo Installed and started.

:done
echo.
echo Done.
pause
exit /b 0

:fail
echo.
echo FAILED. See the messages above.
pause
exit /b 1
