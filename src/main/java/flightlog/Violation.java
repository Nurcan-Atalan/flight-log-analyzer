package flightlog;

/** How often and for how long one limit was exceeded. */
public record Violation(String condition, int samples, double seconds) {
}
