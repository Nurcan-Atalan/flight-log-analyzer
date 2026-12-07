package flightlog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class FlightAnalyzerTests {

    private static final double T0 = 1_000.0;

    private FlightAnalyzerTests() {
    }

    private static TelemetryRecord rec(int seq, double t, double alt, double speed, double battery,
                                       double lat, double lon, double latency) {
        return new TelemetryRecord(t + 0.001, latency, seq, t, alt, speed, 0.0, battery, lat, lon, 90.0);
    }

    private static TelemetryRecord simple(int seq, double t) {
        return rec(seq, T0 + t, 100.0, 20.0, 90.0, 40.9, 29.2, 0.5);
    }

    static void run() {
        Check.section("FlightAnalyzer");
        Limits limits = Limits.defaults();

        Check.test("duration and packet count");
        FlightReport basic = FlightAnalyzer.analyze(
                List.of(simple(1, 0.0), simple(2, 1.0), simple(3, 2.0), simple(4, 3.0)), List.of(), limits);
        Check.near(basic.durationS(), 3.0, 0.0001, "duration");
        Check.equal(basic.packetsReceived(), 4, "received");
        Check.equal(basic.packetsLost(), 0, "lost");
        Check.near(basic.lossPct(), 0.0, 0.0001, "loss percent");

        Check.test("lost packets are found from sequence gaps");
        FlightReport gaps = FlightAnalyzer.analyze(
                List.of(simple(1, 0), simple(2, 1), simple(3, 2), simple(6, 3), simple(7, 4)), List.of(), limits);
        Check.equal(gaps.packetsLost(), 2, "lost");
        Check.near(gaps.lossPct(), 100.0 * 2 / 7, 0.0001, "loss percent");

        Check.test("a sequence restart is not counted as loss");
        List<TelemetryRecord> restart = new ArrayList<>();
        for (int i = 100; i <= 104; i++) {
            restart.add(simple(i, i - 100));       // sender was at sequence 104 ...
        }
        for (int i = 1; i <= 5; i++) {
            restart.add(simple(i, 10 + i));        // ... then restarted at 1
        }
        FlightReport restarted = FlightAnalyzer.analyze(restart, List.of(), limits);
        Check.equal(restarted.sequenceRestarts(), 1, "restarts");
        Check.equal(restarted.packetsLost(), 0, "lost");

        Check.test("altitude and speed statistics");
        List<TelemetryRecord> climb = new ArrayList<>();
        for (int i = 0; i <= 10; i++) {
            climb.add(rec(i, T0 + i, i * 10.0, 20.0 + i, 90.0, 40.9, 29.2, 0.5));
        }
        FlightReport climbReport = FlightAnalyzer.analyze(climb, List.of(), limits);
        Check.near(climbReport.altitude().getMin(), 0.0, 0.0001, "min altitude");
        Check.near(climbReport.altitude().getMax(), 100.0, 0.0001, "max altitude");
        Check.near(climbReport.altitude().getAverage(), 50.0, 0.0001, "mean altitude");
        Check.near(climbReport.speed().getMax(), 30.0, 0.0001, "max speed");

        Check.test("battery drain per minute");
        FlightReport battery = FlightAnalyzer.analyze(List.of(
                rec(1, T0, 100, 20, 100.0, 40.9, 29.2, 0.5),
                rec(2, T0 + 60, 100, 20, 90.0, 40.9, 29.2, 0.5)), List.of(), limits);
        Check.near(battery.batteryDrainPctPerMin(), 10.0, 0.0001, "drain");
        Check.near(battery.batteryStartPct(), 100.0, 0.0001, "start");
        Check.near(battery.batteryEndPct(), 90.0, 0.0001, "end");

        Check.test("distance follows the GPS track");
        List<TelemetryRecord> track = new ArrayList<>();
        for (int i = 0; i <= 3; i++) {
            track.add(rec(i, T0 + i, 100, 20, 90, 40.0 + i * 0.001, 29.0, 0.5));   // 0.001 deg = ~111.19 m
        }
        FlightReport trackReport = FlightAnalyzer.analyze(track, List.of(), limits);
        Check.near(trackReport.distanceM(), 333.58, 0.5, "distance");
        Check.near(trackReport.meanGroundSpeedMs(), 111.19, 0.2, "mean ground speed");

        Check.test("latency statistics use nearest-rank percentile");
        List<TelemetryRecord> latency = new ArrayList<>();
        for (int i = 1; i <= 20; i++) {
            latency.add(rec(i, T0 + i, 100, 20, 90, 40.9, 29.2, i));
        }
        FlightReport latencyReport = FlightAnalyzer.analyze(latency, List.of(), limits);
        Check.near(latencyReport.latencyMeanMs(), 10.5, 0.0001, "mean");
        Check.near(latencyReport.latencyP95Ms(), 19.0, 0.0001, "p95");
        Check.near(latencyReport.latencyMaxMs(), 20.0, 0.0001, "max");

        Check.test("percentile helper");
        double[] sorted = {1, 2, 3, 4, 5};
        Check.near(FlightAnalyzer.percentile(sorted, 50), 3.0, 0.0001, "median");
        Check.near(FlightAnalyzer.percentile(sorted, 100), 5.0, 0.0001, "p100");
        Check.near(FlightAnalyzer.percentile(sorted, 0), 1.0, 0.0001, "p0");

        Check.test("longest gap and where it happened");
        FlightReport gap = FlightAnalyzer.analyze(List.of(
                simple(1, 0.0), simple(2, 0.1), simple(3, 0.2), simple(4, 2.2), simple(5, 2.3)), List.of(), limits);
        Check.near(gap.maxGapS(), 2.0, 0.0001, "gap length");
        Check.near(gap.maxGapAtS(), 0.2, 0.0001, "gap position");

        Check.test("limit violations count samples and time");
        double[] altitudes = {100, 150, 150, 150, 100};
        List<TelemetryRecord> high = new ArrayList<>();
        for (int i = 0; i < altitudes.length; i++) {
            high.add(rec(i + 1, T0 + i * 0.1, altitudes[i], 20, 90, 40.9, 29.2, 0.5));
        }
        Violation above = FlightAnalyzer.analyze(high, List.of(), limits).violations().get(0);
        Check.equal(above.samples(), 3, "samples above limit");
        Check.near(above.seconds(), 0.3, 0.0001, "seconds above limit");

        Check.test("long gaps are not counted as time outside the limit");
        Violation withGap = FlightAnalyzer.violation("test",
                List.of(rec(1, T0, 150, 20, 90, 40.9, 29.2, 0.5), rec(2, T0 + 10, 100, 20, 90, 40.9, 29.2, 0.5)),
                r -> r.altitudeM() > 140);
        Check.equal(withGap.samples(), 1, "samples");
        Check.near(withGap.seconds(), 0.0, 0.0001, "seconds");

        Check.test("input order does not matter");
        List<TelemetryRecord> shuffled = new ArrayList<>(climb);
        Collections.reverse(shuffled);
        FlightReport sortedReport = FlightAnalyzer.analyze(shuffled, List.of(), limits);
        Check.near(sortedReport.durationS(), climbReport.durationS(), 0.0001, "duration");
        Check.equal(sortedReport.packetsLost(), 0, "lost");

        Check.test("alarms: only RAISED events are counted");
        List<AlarmEvent> alarms = List.of(
                new AlarmEvent(T0 + 5, "WARNING", "OVERSPEED", "RAISED", "x"),
                new AlarmEvent(T0 + 7, "WARNING", "OVERSPEED", "CLEARED", "x"),
                new AlarmEvent(T0 + 9, "WARNING", "OVERSPEED", "RAISED", "x"),
                new AlarmEvent(T0 + 2, "CRITICAL", "LINK_LOST", "RAISED", "x"));
        FlightReport withAlarms = FlightAnalyzer.analyze(basic == null ? List.of() : climb, alarms, limits);
        Check.equal(withAlarms.raisedAlarmCounts().get("OVERSPEED"), 2L, "OVERSPEED raised");
        Check.equal(withAlarms.raisedAlarmCounts().get("LINK_LOST"), 1L, "LINK_LOST raised");
        Check.equal(withAlarms.raisedAlarms().size(), 3, "raised events");
        Check.equal(withAlarms.raisedAlarms().get(0).name(), "LINK_LOST", "events are sorted by time");

        Check.test("fewer than two records is an error");
        Check.throwsIllegalArgument(() -> FlightAnalyzer.analyze(List.of(simple(1, 0)), List.of(), limits), "one record");
        Check.throwsIllegalArgument(() -> FlightAnalyzer.analyze(List.of(), List.of(), limits), "no records");
    }
}
