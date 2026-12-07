package flightlog;

/** One alarm state change, as written to alarms_*.csv by the ground station. */
public record AlarmEvent(
        double time,
        String severity,
        String name,
        String state,
        String message) {

    public boolean isRaised() {
        return "RAISED".equals(state);
    }
}
