package flightlog;

import java.util.DoubleSummaryStatistics;
import java.util.List;
import java.util.Map;

/** Result of analysing one flight. All times are in seconds, distances in metres. */
public record FlightReport(
        double startTimestamp,
        double durationS,
        int packetsReceived,
        int packetsLost,
        double lossPct,
        int sequenceRestarts,
        double maxGapS,
        double maxGapAtS,
        DoubleSummaryStatistics altitude,
        DoubleSummaryStatistics speed,
        double batteryStartPct,
        double batteryEndPct,
        double batteryDrainPctPerMin,
        double distanceM,
        double meanGroundSpeedMs,
        double latencyMeanMs,
        double latencyP95Ms,
        double latencyMaxMs,
        List<Violation> violations,
        Map<String, Long> raisedAlarmCounts,
        List<AlarmEvent> raisedAlarms) {
}
