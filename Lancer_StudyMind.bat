@echo off
cd /d "%~dp0"
where java >nul 2>&1
if errorlevel 1 (
  echo Java introuvable. Installe un JDK 17 ou plus recent et configure PATH.
  pause
  exit /b 1
)
java -jar "dist\StudyMind.jar"
if errorlevel 1 pause
