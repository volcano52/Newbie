@echo off
setlocal

if "%JAVAFX_HOME%"=="" (
    if exist "%~dp0javafx-sdk\lib\javafx.controls.jar" (
        set "JAVAFX_HOME=%~dp0javafx-sdk\lib"
    )
)

if "%JAVAFX_HOME%"=="" (
    echo ERROR: JavaFX SDK not found.
    echo Download JavaFX from: https://gluonhq.com/products/javafx/
    echo Make sure the version matches your Java version (run: java --version)
    echo Unzip it as javafx-sdk\ inside the jarvis-project folder.
    pause
    exit /b 1
)

echo JavaFX found at: %JAVAFX_HOME%

set "SRC=%~dp0src"
set "RES=%~dp0resources"
set "OUT=%~dp0out"

if not exist "%OUT%" mkdir "%OUT%"

dir /b /s "%SRC%\com\jarvis\*.java" > "%OUT%\sources.txt"

echo Compiling...
javac -encoding UTF-8 --module-path "%JAVAFX_HOME%" --add-modules javafx.controls,javafx.fxml,javafx.graphics -d "%OUT%" @"%OUT%\sources.txt"

if errorlevel 1 (
    echo.
    echo Compilation failed. See errors above.
    pause
    exit /b 1
)

echo Copying resources...
copy "%RES%\jarvis.css" "%OUT%\jarvis.css" >nul

echo Launching JARVIS...
java --module-path "%JAVAFX_HOME%" --add-modules javafx.controls,javafx.fxml,javafx.graphics -cp "%OUT%" com.jarvis.Jarvis

pause
