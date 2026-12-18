@echo off
cd /d "%~dp0"
where javac >nul 2>&1
if errorlevel 1 (
  echo javac introuvable. Installe un JDK 17 ou plus recent et configure PATH.
  pause
  exit /b 1
)
if not exist build mkdir build
if not exist build\classes mkdir build\classes
javac -encoding UTF-8 --release 17 -sourcepath src/main/java -d build/classes src/main/java/ma/emsi/studymind/Main.java
if errorlevel 1 exit /b 1
copy /y src\main\resources\schema.sql build\classes\schema.sql >nul
jar --create --file dist\StudyMind.jar --manifest dist\MANIFEST.MF -C build\classes .
if errorlevel 1 exit /b 1
echo Compilation reussie.
