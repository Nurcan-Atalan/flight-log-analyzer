package flightlog;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the CSV logs written by the ground station.
 *
 * Columns are found by their header name, so their order does not matter.
 * Damaged data lines are skipped and counted instead of stopping the program.
 */
public final class CsvLogReader {

    /** Parsed items plus the number of data lines that could not be parsed. */
    public record Result<T>(List<T> items, int skippedLines) {
    }

    private static final List<String> TELEMETRY_COLUMNS = List.of(
            "recv_time", "latency_ms", "seq", "timestamp", "altitude_m", "speed_ms",
            "accel_ms2", "battery_pct", "lat", "lon", "heading_deg");
    private static final List<String> ALARM_COLUMNS = List.of(
            "time", "severity", "name", "state", "message");

    private CsvLogReader() {
    }

    public static Result<TelemetryRecord> readTelemetry(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        Map<String, Integer> index = headerIndex(lines, TELEMETRY_COLUMNS, path);

        List<TelemetryRecord> items = new ArrayList<>();
        int skipped = 0;
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) {
                continue;
            }
            try {
                List<String> f = parseLine(lines.get(i));
                items.add(new TelemetryRecord(
                        number(f, index, "recv_time"),
                        number(f, index, "latency_ms"),
                        Integer.parseInt(text(f, index, "seq")),
                        number(f, index, "timestamp"),
                        number(f, index, "altitude_m"),
                        number(f, index, "speed_ms"),
                        number(f, index, "accel_ms2"),
                        number(f, index, "battery_pct"),
                        number(f, index, "lat"),
                        number(f, index, "lon"),
                        number(f, index, "heading_deg")));
            } catch (RuntimeException e) {
                skipped++;   // bad number, missing field, ...
            }
        }
        return new Result<>(items, skipped);
    }

    public static Result<AlarmEvent> readAlarms(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        Map<String, Integer> index = headerIndex(lines, ALARM_COLUMNS, path);

        List<AlarmEvent> items = new ArrayList<>();
        int skipped = 0;
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) {
                continue;
            }
            try {
                List<String> f = parseLine(lines.get(i));
                items.add(new AlarmEvent(
                        number(f, index, "time"),
                        text(f, index, "severity"),
                        text(f, index, "name"),
                        text(f, index, "state"),
                        text(f, index, "message")));
            } catch (RuntimeException e) {
                skipped++;
            }
        }
        return new Result<>(items, skipped);
    }

    /** Splits one CSV line. Understands "quoted, fields" and "" as an escaped quote. */
    static List<String> parseLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        fields.add(current.toString());
        return fields;
    }

    private static Map<String, Integer> headerIndex(List<String> lines, List<String> required, Path path) {
        if (lines.isEmpty() || lines.get(0).isBlank()) {
            throw new IllegalArgumentException("The file is empty: " + path);
        }
        String header = lines.get(0);
        if (header.startsWith("\uFEFF")) {
            header = header.substring(1);   // byte order mark added by some editors
        }
        List<String> names = parseLine(header);
        Map<String, Integer> index = new HashMap<>();
        for (int i = 0; i < names.size(); i++) {
            index.put(names.get(i).trim(), i);
        }
        List<String> missing = new ArrayList<>();
        for (String column : required) {
            if (!index.containsKey(column)) {
                missing.add(column);
            }
        }
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException(
                    "Missing column(s) " + missing + " in " + path + ". Is this the right kind of log file?");
        }
        return index;
    }

    private static String text(List<String> fields, Map<String, Integer> index, String column) {
        return fields.get(index.get(column)).trim();
    }

    private static double number(List<String> fields, Map<String, Integer> index, String column) {
        double value = Double.parseDouble(text(fields, index, column));
        if (!Double.isFinite(value)) {
            throw new NumberFormatException("not a finite number: " + value);
        }
        return value;
    }
}
