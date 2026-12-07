package flightlog;

/** Limits used to count how long the flight was outside the allowed range. */
public record Limits(
        double altitudeMaxM,
        double altitudeMinM,
        double speedMaxMs,
        double batteryWarningPct) {

    /** Same defaults as the Python ground station (alarms.py). */
    public static Limits defaults() {
        return new Limits(140.0, 95.0, 24.5, 20.0);
    }
}
