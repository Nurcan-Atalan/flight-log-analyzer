package flightlog;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

final class CsvLogReaderTests {

    private static final String TELEMETRY_HEADER =
            "recv_time,latency_ms,seq,timestamp,altitude_m,speed_ms,accel_ms2,battery_pct,lat,lon,heading_deg";

    private CsvLogReaderTests() {
    }

    static void run() throws IOException {
        Check.section("CsvLogReader");

        Check.test("parseLine splits plain fields");
        Check.equal(CsvLogReader.parseLine("a,b,c"), List.of("a", "b", "c"), "plain");

        Check.test("parseLine keeps empty fields");
        Check.equal(CsvLogReader.parseLine("a,,c,"), List.of("a", "", "c", ""), "empty fields");

        Check.test("parseLine understands quoted commas and escaped quotes");
        Check.equal(CsvLogReader.parseLine("\"x,y\",z"), List.of("x,y", "z"), "quoted comma");
        Check.equal(CsvLogReader.parseLine("\"say \"\"hi\"\"\",1"), List.of("say \"hi\"", "1"), "escaped quote");

        Check.test("readTelemetry reads good lines and skips damaged ones");
        Path file = write(TELEMETRY_HEADER + "\r\n"
                + "10.5,0.2,1,10.0,100.0,22.0,0.1,90.0,40.9,29.2,90.0\r\n"
                + "\r\n"
                + "10.6,0.3,2,10.1,101.0,22.5,0.2,89.9,40.9,29.2,91.0\r\n"
                + "this,is,not,a,valid,line\r\n"
                + "10.7,abc,3,10.2,102.0,22.5,0.2,89.8,40.9,29.2,92.0\r\n");
        CsvLogReader.Result<TelemetryRecord> result = CsvLogReader.readTelemetry(file);
        Check.equal(result.items().size(), 2, "good lines");
        Check.equal(result.skippedLines(), 2, "skipped lines");
        Check.equal(result.items().get(1).seq(), 2, "second record seq");
        Check.near(result.items().get(1).altitudeM(), 101.0, 0.0001, "second record altitude");

        Check.test("column order in the header does not matter");
        Path reordered = write("seq,timestamp,recv_time,latency_ms,altitude_m,speed_ms,accel_ms2,"
                + "battery_pct,lat,lon,heading_deg\n"
                + "7,20.0,20.5,0.4,150.0,23.0,0.0,80.0,41.0,29.0,10.0\n");
        TelemetryRecord record = CsvLogReader.readTelemetry(reordered).items().get(0);
        Check.equal(record.seq(), 7, "seq");
        Check.near(record.timestamp(), 20.0, 0.0001, "timestamp");
        Check.near(record.recvTime(), 20.5, 0.0001, "recvTime");

        Check.test("non-finite numbers are rejected");
        Path nan = write(TELEMETRY_HEADER + "\n1,0.1,1,1,NaN,22,0,90,40,29,90\n");
        Check.equal(CsvLogReader.readTelemetry(nan).skippedLines(), 1, "NaN line skipped");

        Check.test("a missing column is reported");
        Path missing = write("seq,timestamp\n1,2\n");
        Check.throwsIllegalArgument(() -> {
            try {
                CsvLogReader.readTelemetry(missing);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }, "missing columns");

        Check.test("an empty file is reported");
        Path empty = write("");
        Check.throwsIllegalArgument(() -> {
            try {
                CsvLogReader.readTelemetry(empty);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }, "empty file");

        Check.test("readAlarms reads quoted messages");
        Path alarms = write("time,severity,name,state,message\r\n"
                + "100.5,WARNING,OVERSPEED,RAISED,\"Speed 25 m/s, limit 24.5\"\r\n"
                + "101.5,WARNING,OVERSPEED,CLEARED,Back to normal\r\n");
        CsvLogReader.Result<AlarmEvent> parsed = CsvLogReader.readAlarms(alarms);
        Check.equal(parsed.items().size(), 2, "alarm count");
        Check.equal(parsed.items().get(0).message(), "Speed 25 m/s, limit 24.5", "quoted message");
        Check.that(parsed.items().get(0).isRaised(), "first alarm is RAISED");
        Check.that(!parsed.items().get(1).isRaised(), "second alarm is not RAISED");
    }

    private static Path write(String content) throws IOException {
        Path file = Files.createTempFile("flightlog-test", ".csv");
        Files.writeString(file, content, StandardCharsets.UTF_8);
        file.toFile().deleteOnExit();
        return file;
    }
}
