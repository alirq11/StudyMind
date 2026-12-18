@echo off
cd /d "%~dp0"
call Compiler_StudyMind.bat
if errorlevel 1 goto fail
if not exist build\test-classes mkdir build\test-classes
javac -encoding UTF-8 --release 17 -cp "build\classes;dist\lib\*" -d build\test-classes src/test/java/ma/emsi/studymind/SmokeTest.java
if errorlevel 1 goto fail
java -cp "dist\StudyMind.jar;build\test-classes" ma.emsi.studymind.SmokeTest
if errorlevel 1 goto fail
pause
exit /b 0
:fail
echo Les tests ou la compilation ont echoue.
pause
exit /b 1
