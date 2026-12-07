package flightlog;

import java.util.List;
import java.util.Locale;

final class ReportWriterTests {

    private ReportWriterTests() {
    }

    private static TelemetryRecord rec(int seq, double t, double alt) {
        return new TelemetryRecord(t, 0.25, seq, t, alt, 22.5, 0.0, 90.0 - t, 40.9, 29.2 + t * 0.0001, 90.0);
    }

    static void run() {
        Check.section("ReportWriter");

        FlightReport report = FlightAnalyzer.analyze(
                List.of(rec(1, 1000.0, 100.0), rec(2, 1012.5, 130.5), rec(3, 1025.0, 120.0)),
                List.of(new AlarmEvent(1010.0, "WARNING", "OVERSPEED", "RAISED", "Speed 25.0 m/s")),
                Limits.defaults());

        Check.test("report contains the main sections");
        String text = ReportWriter.toMarkdown(report, "flight.csv");
        for (String heading : List.of("# Flight Report", "## Summary", "## Altitude and speed",
                "## Battery", "## Link latency", "## Limit violations", "## Alarms")) {
            Check.that(text.contains(heading), "missing heading: " + heading);
        }
        Check.that(text.contains("flight.csv"), "source name is shown");
        Check.that(text.contains("OVERSPEED"), "alarm is listed");
        Check.that(text.contains("Duration | 25.0 s (00:25)"), "duration line");

        Check.test("numbers use a dot even on a Turkish computer");
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            String turkish = ReportWriter.toMarkdown(report, "flight.csv");
            Check.that(turkish.contains("25.0 s"), "dot as decimal separator");
            Check.that(!turkish.matches("(?s).*\\d,\\d.*"), "no comma between digits");
        } finally {
            Locale.setDefault(original);
        }

        Check.test("report is plain ASCII");
        boolean ascii = text.chars().allMatch(c -> c < 128);
        Check.that(ascii, "only ASCII characters");

        Check.test("clock formatting");
        Check.equal(ReportWriter.clock(0), "00:00", "zero");
        Check.equal(ReportWriter.clock(65.4), "01:05", "one minute five");
        Check.equal(ReportWriter.clock(-3), "00:00", "negative shows as zero");
    }
}
