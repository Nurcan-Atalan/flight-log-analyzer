package flightlog;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Formats a {@link FlightReport} as Markdown text.
 *
 * Numbers are always formatted with Locale.ROOT. Without that, a computer set
 * to Turkish would print "12,5" instead of "12.5". The text is plain ASCII so
 * it also looks right in the Windows console.
 */
public final class ReportWriter {

    private ReportWriter() {
    }

    public static String toMarkdown(FlightReport r, String sourceName) {
        StringBuilder out = new StringBuilder();
        out.append("# Flight Report\n\n");
        out.append("Source: ").append(sourceName).append("\n\n");

        out.append("## Summary\n\n");
        out.append("| Item | Value |\n| --- | --- |\n");
        row(out, "Duration", f("%.1f s (%s)", r.durationS(), clock(r.durationS())));
        row(out, "Packets received", String.valueOf(r.packetsReceived()));
        row(out, "Packets lost", f("%d (%.1f %%)", r.packetsLost(), r.lossPct()));
        if (r.sequenceRestarts() > 0) {
            row(out, "Sender restarts", String.valueOf(r.sequenceRestarts()));
        }
        row(out, "Longest gap between packets", f("%.1f s at %s", r.maxGapS(), clock(r.maxGapAtS())));
        row(out, "Distance flown", f("%.0f m", r.distanceM()));
        row(out, "Mean ground speed", f("%.1f m/s", r.meanGroundSpeedMs()));

        out.append("\n## Altitude and speed\n\n");
        out.append("| | Min | Mean | Max |\n| --- | --- | --- | --- |\n");
        out.append(f("| Altitude (m) | %.1f | %.1f | %.1f |\n",
                r.altitude().getMin(), r.altitude().getAverage(), r.altitude().getMax()));
        out.append(f("| Speed (m/s) | %.1f | %.1f | %.1f |\n",
                r.speed().getMin(), r.speed().getAverage(), r.speed().getMax()));

        out.append("\n## Battery\n\n");
        out.append(f("- Start: %.1f %%\n- End: %.1f %%\n- Used: %.1f %%\n- Drain: %.2f %% per minute\n",
                r.batteryStartPct(), r.batteryEndPct(),
                r.batteryStartPct() - r.batteryEndPct(), r.batteryDrainPctPerMin()));

        out.append("\n## Link latency\n\n");
        out.append(f("- Mean: %.2f ms\n- 95th percentile: %.2f ms\n- Max: %.2f ms\n",
                r.latencyMeanMs(), r.latencyP95Ms(), r.latencyMaxMs()));

        out.append("\n## Limit violations\n\n");
        out.append("| Condition | Samples | Time (s) |\n| --- | --- | --- |\n");
        for (Violation v : r.violations()) {
            out.append(f("| %s | %d | %.1f |\n", v.condition(), v.samples(), v.seconds()));
        }

        out.append("\n## Alarms\n\n");
        if (r.raisedAlarms().isEmpty()) {
            out.append("No alarms were raised (or no alarm file was given).\n");
        } else {
            out.append("| Alarm | Times raised |\n| --- | --- |\n");
            for (Map.Entry<String, Long> entry : r.raisedAlarmCounts().entrySet()) {
                out.append(f("| %s | %d |\n", entry.getKey(), entry.getValue()));
            }
            out.append("\nTimeline (time since the first telemetry sample):\n\n");
            List<AlarmEvent> alarms = r.raisedAlarms();
            for (AlarmEvent alarm : alarms) {
                double offset = alarm.time() - r.startTimestamp();
                out.append(f("- %s  %s %s: %s\n", clock(offset), alarm.severity(), alarm.name(), alarm.message()));
            }
        }
        return out.toString();
    }

    /** Seconds as mm:ss (a negative value is shown as 00:00). */
    static String clock(double seconds) {
        int total = (int) Math.round(Math.max(0.0, seconds));
        return f("%02d:%02d", total / 60, total % 60);
    }

    private static void row(StringBuilder out, String name, String value) {
        out.append("| ").append(name).append(" | ").append(value).append(" |\n");
    }

    private static String f(String format, Object... args) {
        return String.format(Locale.ROOT, format, args);
    }
}
