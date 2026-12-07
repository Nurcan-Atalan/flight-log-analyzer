package flightlog;

final class GeoUtilsTests {

    private GeoUtilsTests() {
    }

    static void run() {
        Check.section("GeoUtils");

        Check.test("same point has zero distance");
        Check.near(GeoUtils.haversineMeters(40.9, 29.2, 40.9, 29.2), 0.0, 0.0001, "distance");

        Check.test("one degree of latitude is about 111.19 km");
        Check.near(GeoUtils.haversineMeters(0, 0, 1, 0), 111_195.0, 50.0, "1 degree latitude");

        Check.test("one degree of longitude shrinks with latitude");
        double atEquator = GeoUtils.haversineMeters(0, 0, 0, 1);
        double at60 = GeoUtils.haversineMeters(60, 0, 60, 1);
        Check.near(at60 / atEquator, 0.5, 0.001, "ratio at 60 degrees");

        Check.test("Istanbul to Ankara is about 349 km");
        Check.near(GeoUtils.haversineMeters(41.0082, 28.9784, 39.9334, 32.8597), 349_356.0, 500.0, "Istanbul-Ankara");

        Check.test("distance is symmetric");
        double there = GeoUtils.haversineMeters(41.0, 29.0, 40.0, 30.0);
        double back = GeoUtils.haversineMeters(40.0, 30.0, 41.0, 29.0);
        Check.near(there, back, 0.0001, "A-B equals B-A");
    }
}
