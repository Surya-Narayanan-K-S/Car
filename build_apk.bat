@echo off
echo ========================================
echo Building EtaDrive Android App (APK)
echo Developed by Eta Helix for TECHGIUM V2V
echo ========================================
call gradlew.bat assembleDebug
if %errorlevel% neq 0 (
    echo Build failed!
    pause
    exit /b %errorlevel%
)
echo ========================================
echo Build Successful!
echo APK located at: app\build\outputs\apk\debug\app-debug.apk
echo ========================================
pause
