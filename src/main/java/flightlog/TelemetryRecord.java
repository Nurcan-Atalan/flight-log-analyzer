package flightlog;

/** One telemetry sample, as written to telemetry_*.csv by the ground station. */
public record TelemetryRecord(
        double recvTime,
        double latencyMs,
        int seq,
        double timestamp,
        double altitudeM,
        double speedMs,
        double accelMs2,
        double batteryPct,
        double lat,
        double lon,
        double headingDeg) {
}
