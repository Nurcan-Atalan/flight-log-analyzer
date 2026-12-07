# Flight Log Analyzer (Java)

A command line tool that reads the CSV logs recorded by the Python ground station and turns them into a readable flight report: duration, link quality, altitude and speed statistics, battery use, distance flown, time spent outside the limits and an alarm timeline.

It is the third part of a small UAV data pipeline:

```
C flight core / Python simulator  -->  Python ground station  -->  CSV logs  -->  Java Flight Log Analyzer
(uav-flight-core-c)                    (telemetry-ground-station)                   (this project)
```

Pure Java, no external libraries, no build tool needed.

## Features

- Reads `telemetry_*.csv` and `alarms_*.csv` files (columns are found by name, so their order does not matter)
- **Link quality:** packets received and lost (from sequence gaps), loss percentage, longest gap, sender restarts, latency (mean, 95th percentile, max)
- **Flight statistics:** altitude and speed (min, mean, max), battery use and drain per minute
- **Distance flown** from the GPS track, using the haversine formula
- **Limit violations:** how many samples and how many seconds the flight was outside the altitude, speed and battery limits
- **Alarm timeline:** which alarms were raised and when
- Report is printed as Markdown and can be saved to a file
- Damaged lines are skipped and counted, a wrong or empty file gives a clear error message

## Example

```
java -cp out flightlog.Main sample-data/telemetry_sample.csv sample-data/alarms_sample.csv
```

```
# Flight Report

## Summary

| Item | Value |
| --- | --- |
| Duration | 42.4 s (00:42) |
| Packets received | 360 |
| Packets lost | 34 (8.6 %) |
| Longest gap between packets | 3.1 s at 00:18 |
| Distance flown | 915 m |
| Mean ground speed | 21.6 m/s |

## Limit violations

| Condition | Samples | Time (s) |
| --- | --- | --- |
| Altitude above 140.0 m | 229 | 25.1 |
| Speed above 24.5 m/s | 109 | 12.0 |
| Battery below 20.0 % | 69 | 7.3 |

## Alarms

- 00:10  WARNING OVERSPEED: Speed 24.6 m/s (limit 24.5 m/s)
- 00:15  WARNING HIGH_ALTITUDE: Altitude 140.5 m (limit 140 m)
- 00:19  CRITICAL LINK_LOST: No telemetry received
...
```

The sample data in `sample-data/` was recorded with the Python ground station (battery drain was sped up on purpose to trigger the battery alarms).

## Build and run (Windows)

Requires a JDK (Java 17 or newer). In PowerShell, from the project folder:

```
.\build.bat                                                    compile everything
.\run.bat sample-data\telemetry_sample.csv sample-data\alarms_sample.csv
.\run.bat sample-data\telemetry_sample.csv --out report.md     also save the report
.\test.bat                                                     build and run the unit tests
```

On Linux/macOS:

```
mkdir -p out && javac -d out $(find src -name "*.java")
java -cp out flightlog.Main sample-data/telemetry_sample.csv sample-data/alarms_sample.csv
java -cp out flightlog.TestRunner
```

## Design notes

- **Locale-safe output:** numbers are formatted with `Locale.ROOT`. On a computer set to Turkish, plain `String.format` would print `12,5` instead of `12.5`. A unit test sets the default locale to Turkish to make sure this stays correct.
- **Robust input:** a small CSV parser handles quoted fields and escaped quotes; damaged lines are counted and reported instead of crashing the program.
- **Sequence restarts:** when the sender restarts, the sequence number jumps back. A drop of more than 50 is treated as a restart, not as lost packets.
- **Time outside limits:** time steps longer than one second (link gaps) are not counted, so a pause in the data does not inflate the numbers.
- **Immutable results:** the data and the report are Java records.
- **No dependencies:** a tiny assertion helper replaces a test library, so the tests run anywhere a JDK is installed.

## Project structure

```
src/main/java/flightlog/   TelemetryRecord, AlarmEvent, Limits, Violation, FlightReport (records)
                           CsvLogReader, GeoUtils, FlightAnalyzer, ReportWriter, Main
src/test/java/flightlog/   unit tests and a small assertion helper
sample-data/               a recorded sample flight
```

## Roadmap

- [x] CSV reading, flight statistics, limit violations, alarm timeline, Markdown report
- [x] Unit tests (76 checks)
- [ ] Steepest climb and descent rate
- [ ] Compare two flights
- [ ] Charts in the report (HTML)
