@echo off
rem Compiles the program and the tests into the "out" folder (needs the JDK: javac).
if exist out rmdir /s /q out
mkdir out
dir /s /b src\*.java > out\sources.txt
javac -Xlint:all -d out @out\sources.txt
if errorlevel 1 exit /b 1
echo Build OK
