@echo off
setlocal
if not exist out mkdir out
javac -encoding UTF-8 -d out src\common\*.java src\server\*.java src\client\*.java src\gui\*.java
if errorlevel 1 exit /b 1
echo Build succeeded. Compiled classes are in out\.
