@echo off
setlocal
set ROOT=%~dp0..
set BUILD_DIR=%ROOT%\build\java
if not exist "%BUILD_DIR%" mkdir "%BUILD_DIR%"
javac -encoding UTF-8 -d "%BUILD_DIR%" "%ROOT%\src\java\DirectorioCM.java"
if errorlevel 1 exit /b %errorlevel%
java -cp "%BUILD_DIR%" DirectorioCM %*
