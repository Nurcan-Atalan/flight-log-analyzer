package flightlog;

/** Tiny assertion helper (no external test library needed). */
final class Check {

    static int checks = 0;
    static int failed = 0;

    private Check() {
    }

    static void that(boolean condition, String message) {
        checks++;
        if (!condition) {
            failed++;
            System.out.println("    FAIL: " + message);
        }
    }

    static void equal(Object actual, Object expected, String message) {
        that(expected.equals(actual), message + " (expected " + expected + ", got " + actual + ")");
    }

    static void near(double actual, double expected, double tolerance, String message) {
        that(Math.abs(actual - expected) <= tolerance,
                message + " (expected " + expected + " +/- " + tolerance + ", got " + actual + ")");
    }

    static void throwsIllegalArgument(Runnable action, String message) {
        checks++;
        try {
            action.run();
            failed++;
            System.out.println("    FAIL: " + message + " (no exception thrown)");
        } catch (IllegalArgumentException expected) {
            // this is what we want
        } catch (RuntimeException other) {
            failed++;
            System.out.println("    FAIL: " + message + " (wrong exception: " + other + ")");
        }
    }

    static void section(String name) {
        System.out.println(name);
    }

    static void test(String name) {
        System.out.println("  " + name);
    }
}
