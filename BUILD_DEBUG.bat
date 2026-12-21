@echo off
setlocal
cd /d "%~dp0"
if not defined JAVA_HOME if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\java.exe" set "JAVA_HOME=%ProgramFiles%\Android\Android Studio\jbr"
if not defined ANDROID_HOME if exist "%LOCALAPPDATA%\Android\Sdk" set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
call gradlew.bat :app:assembleDebug :app:testDebugUnitTest
if errorlevel 1 (
 echo Build failed. Check Android Studio, Android SDK 35, JDK 17 and network.
 pause
 exit /b 1
)
echo APK: app\build\outputs\apk\debug\app-debug.apk
pause
