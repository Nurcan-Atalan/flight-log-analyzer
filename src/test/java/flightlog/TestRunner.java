package flightlog;

/** Runs all tests. Usage: java -cp out flightlog.TestRunner */
public final class TestRunner {

    private TestRunner() {
    }

    public static void main(String[] args) throws Exception {
        GeoUtilsTests.run();
        CsvLogReaderTests.run();
        FlightAnalyzerTests.run();
        ReportWriterTests.run();

        System.out.println();
        System.out.println(Check.checks + " checks, " + Check.failed + " failed");
        if (Check.failed == 0) {
            System.out.println("ALL TESTS PASSED");
        } else {
            System.exit(1);
        }
    }
}
