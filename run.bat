@echo off
rem Analyses a flight log. Example: run.bat sample-data\telemetry_sample.csv sample-data\alarms_sample.csv
if not exist out\flightlog\Main.class call build.bat
if errorlevel 1 exit /b 1
java -cp out flightlog.Main %*
