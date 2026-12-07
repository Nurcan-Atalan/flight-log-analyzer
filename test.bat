@echo off
rem Builds everything and runs the unit tests.
call build.bat
if errorlevel 1 exit /b 1
java -cp out flightlog.TestRunner
