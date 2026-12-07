package flightlog;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.DoubleSummaryStatistics;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Turns raw telemetry (and optional alarm events) into a {@link FlightReport}. */
public final class FlightAnalyzer {

    /** A sequence number that drops by more than this means the sender restarted. */
    static final int RESTART_SEQ_JUMP = 50;
    /** Time steps longer than this are not counted as "time outside limits" (link gap). */
    static final double MAX_VIOLATION_STEP_S = 1.0;

    private FlightAnalyzer() {
    }

    public static FlightReport analyze(List<TelemetryRecord> data, List<AlarmEvent> alarms, Limits limits) {
        if (data.size() < 2) {
            throw new IllegalArgumentException(
                    "At least 2 telemetry records are needed, found " + data.size());
        }

        List<TelemetryRecord> records = new ArrayList<>(data);
        records.sort(Comparator.comparingDouble(TelemetryRecord::timestamp));
        TelemetryRecord first = records.get(0);
        TelemetryRecord last = records.get(records.size() - 1);
        double duration = last.timestamp() - first.timestamp();

        int lost = 0;
        int restarts = 0;
        double maxGap = 0.0;
        double maxGapAt = 0.0;
        double distance = 0.0;
        for (int i = 1; i < records.size(); i++) {
            TelemetryRecord previous = records.get(i - 1);
            TelemetryRecord current = records.get(i);

            if (current.seq() > previous.seq()) {
                lost += current.seq() - previous.seq() - 1;
            } else if (previous.seq() - current.seq() > RESTART_SEQ_JUMP) {
                restarts++;
            }

            double gap = current.timestamp() - previous.timestamp();
            if (gap > maxGap) {
                maxGap = gap;
                maxGapAt = previous.timestamp() - first.timestamp();
            }

            distance += GeoUtils.haversineMeters(previous.lat(), previous.lon(), current.lat(), current.lon());
        }

        int received = records.size();
        double lossPct = 100.0 * lost / (received + lost);

        DoubleSummaryStatistics altitude = records.stream().mapToDouble(TelemetryRecord::altitudeM).summaryStatistics();
        DoubleSummaryStatistics speed = records.stream().mapToDouble(TelemetryRecord::speedMs).summaryStatistics();

        double drainPerMinute = duration > 0.0
                ? (first.batteryPct() - last.batteryPct()) / (duration / 60.0)
                : 0.0;
        double meanGroundSpeed = duration > 0.0 ? distance / duration : 0.0;

        double[] latencies = records.stream().mapToDouble(TelemetryRecord::latencyMs).sorted().toArray();
        double latencyMean = Arrays.stream(latencies).average().orElse(0.0);

        List<Violation> violations = List.of(
                violation(String.format(Locale.ROOT, "Altitude above %.1f m", limits.altitudeMaxM()),
                        records, r -> r.altitudeM() > limits.altitudeMaxM()),
                violation(String.format(Locale.ROOT, "Altitude below %.1f m", limits.altitudeMinM()),
                        records, r -> r.altitudeM() < limits.altitudeMinM()),
                violation(String.format(Locale.ROOT, "Speed above %.1f m/s", limits.speedMaxMs()),
                        records, r -> r.speedMs() > limits.speedMaxMs()),
                violation(String.format(Locale.ROOT, "Battery below %.1f %%", limits.batteryWarningPct()),
                        records, r -> r.batteryPct() < limits.batteryWarningPct()));

        List<AlarmEvent> raised = alarms.stream()
                .filter(AlarmEvent::isRaised)
                .sorted(Comparator.comparingDouble(AlarmEvent::time))
                .toList();
        Map<String, Long> raisedCounts = raised.stream()
                .collect(Collectors.groupingBy(AlarmEvent::name, TreeMap::new, Collectors.counting()));

        return new FlightReport(
                first.timestamp(), duration,
                received, lost, lossPct, restarts,
                maxGap, maxGapAt,
                altitude, speed,
                first.batteryPct(), last.batteryPct(), drainPerMinute,
                distance, meanGroundSpeed,
                latencyMean, percentile(latencies, 95.0), latencies[latencies.length - 1],
                violations, raisedCounts, raised);
    }

    /** Counts the samples that break a limit and adds up the time spent outside it. */
    static Violation violation(String condition, List<TelemetryRecord> records, Predicate<TelemetryRecord> breaksLimit) {
        int samples = 0;
        double seconds = 0.0;
        for (int i = 0; i < records.size(); i++) {
            TelemetryRecord record = records.get(i);
            if (!breaksLimit.test(record)) {
                continue;
            }
            samples++;
            if (i + 1 < records.size()) {
                double step = records.get(i + 1).timestamp() - record.timestamp();
                if (step <= MAX_VIOLATION_STEP_S) {
                    seconds += step;
                }
            }
        }
        return new Violation(condition, samples, seconds);
    }

    /** Nearest-rank percentile of an ascending sorted array (p in 0..100). */
    static double percentile(double[] sorted, double p) {
        int rank = (int) Math.ceil(p / 100.0 * sorted.length);
        int index = Math.max(1, rank) - 1;
        return sorted[Math.min(index, sorted.length - 1)];
    }
}
