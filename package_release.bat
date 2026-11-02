@echo off
setlocal
cd /d "%~dp0"

set "APP_NAME=TiebaLite"
set "GRADLE_FILE=app\build.gradle.kts"
set "GRADLE_BACKUP=app\build.gradle.kts.bak"
set "VERSION_TMP=%TEMP%\tiebalite_version.txt"

echo [1/3] Bumping version...
copy /y "%GRADLE_FILE%" "%GRADLE_BACKUP%" >nul
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0bump_version.ps1" -OutputFile "%VERSION_TMP%"
if errorlevel 1 (
    echo ERROR: Failed to bump version. Restoring previous version...
    move /y "%GRADLE_BACKUP%" "%GRADLE_FILE%" >nul
    goto :done
)
for /f "usebackq tokens=1,2" %%A in ("%VERSION_TMP%") do (
    set "APP_VERSION=%%A"
    set "APP_VERSION_CODE=%%B"
)
del "%VERSION_TMP%" >nul 2>&1
if not defined APP_VERSION (
    echo ERROR: Failed to read the new version.
    move /y "%GRADLE_BACKUP%" "%GRADLE_FILE%" >nul
    goto :done
)

echo [2/3] Building release APK...
call gradlew.bat assembleRelease
if errorlevel 1 (
    echo.
    echo Build failed. Restoring previous version...
    move /y "%GRADLE_BACKUP%" "%GRADLE_FILE%" >nul
    echo Check that JDK 17+ is installed and JAVA_HOME is set.
    goto :done
)
del "%GRADLE_BACKUP%" >nul 2>&1

set "APK_DIR=app\build\outputs\apk\release"
set "APK_SRC=%APK_DIR%\app-release.apk"
if not exist "%APK_SRC%" set "APK_SRC=%APK_DIR%\app-release-unsigned.apk"
set "TARGET=%APP_NAME%-release-%APP_VERSION%.apk"
if not exist "%APK_SRC%" (
    echo ERROR: No APK found at %APK_SRC%
    goto :done
)

echo [3/3] Copying APK to project root...
copy /y "%APK_SRC%" "%~dp0%TARGET%" >nul
if errorlevel 1 (
    echo ERROR: Failed to copy APK to the project root.
    goto :done
)

for %%F in ("%~dp0%APP_NAME%-release-*.apk" "%~dp0%APP_NAME%-release.apk") do (
    if /i not "%%~fF"=="%~dp0%TARGET%" del /q "%%~fF" >nul 2>&1
)

echo Done: %TARGET%
echo.
echo NOTE: Release build is unsigned unless a signing config is added.

:done
echo.
pause
exit /b
