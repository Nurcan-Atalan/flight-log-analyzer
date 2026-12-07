package flightlog;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Command line entry point. */
public final class Main {

    private static final String USAGE = """
            Flight Log Analyzer

            Usage:
              java -cp out flightlog.Main <telemetry.csv> [alarms.csv] [--out report.md]

            Reads the CSV logs written by the ground station and prints a flight report.
              telemetry.csv   telemetry_*.csv from the ground station (required)
              alarms.csv      alarms_*.csv from the same session (optional)
              --out FILE      also write the report to FILE
            """;

    private Main() {
    }

    public static void main(String[] args) {
        System.exit(run(args));
    }

    /** Runs the program and returns the exit code (0 = success). */
    static int run(String[] args) {
        Path telemetryPath = null;
        Path alarmsPath = null;
        Path outPath = null;

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (arg.equals("--help") || arg.equals("-h")) {
                System.out.print(USAGE);
                return 0;
            } else if (arg.equals("--out")) {
                if (i + 1 >= args.length) {
                    System.err.println("Error: --out needs a file name.");
                    return 2;
                }
                outPath = Path.of(args[++i]);
            } else if (telemetryPath == null) {
                telemetryPath = Path.of(arg);
            } else if (alarmsPath == null) {
                alarmsPath = Path.of(arg);
            } else {
                System.err.println("Error: unexpected argument: " + arg);
                return 2;
            }
        }
        if (telemetryPath == null) {
            System.out.print(USAGE);
            return 1;
        }

        try {
            CsvLogReader.Result<TelemetryRecord> telemetry = CsvLogReader.readTelemetry(telemetryPath);
            CsvLogReader.Result<AlarmEvent> alarms = alarmsPath == null
                    ? new CsvLogReader.Result<>(java.util.List.of(), 0)
                    : CsvLogReader.readAlarms(alarmsPath);

            if (telemetry.skippedLines() > 0) {
                System.err.println("Warning: skipped " + telemetry.skippedLines()
                        + " damaged line(s) in " + telemetryPath);
            }
            if (alarms.skippedLines() > 0) {
                System.err.println("Warning: skipped " + alarms.skippedLines()
                        + " damaged line(s) in " + alarmsPath);
            }

            FlightReport report = FlightAnalyzer.analyze(telemetry.items(), alarms.items(), Limits.defaults());
            String markdown = ReportWriter.toMarkdown(report, telemetryPath.getFileName().toString());
            System.out.print(markdown);

            if (outPath != null) {
                Files.writeString(outPath, markdown, StandardCharsets.UTF_8);
                System.out.println("\nReport saved to " + outPath);
            }
            return 0;
        } catch (IOException e) {
            System.err.println("Error: cannot read the file: " + e.getMessage());
            return 1;
        } catch (IllegalArgumentException e) {
            System.err.println("Error: " + e.getMessage());
            return 2;
        }
    }
}
