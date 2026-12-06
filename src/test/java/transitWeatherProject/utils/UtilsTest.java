package transitWeatherProject.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class UtilsTest {

    // Long enough for any clock to measure.
    private static final long PAUSE_MILLIS = 50;

    // ---------- packaged files ----------

    @Test
    void readsAPackagedTextFile()
        throws Exception
    {
        final String spec = ClasspathResources.readUtf8("/queries/TestStops.properties");

        assertTrue(spec.startsWith("title=Stops in a neighbourhood"), spec);
        assertTrue(spec.contains("MinLatitude.default=MIN BusStop.Latitude"), spec);
    }

    @Test
    void readsAPackagedFileOfTheApplication()
        throws Exception
    {
        assertTrue(ClasspathResources.readUtf8("/schema.sql").contains("CREATE TABLE"));
    }

    // ---------- stopwatches ----------

    @Test
    void aNewStopwatchStartsFromNow() {
        final double elapsed = Stopwatch.start().elapsedSeconds();

        assertTrue(elapsed >= 0, "elapsed: " + elapsed);
    }

    @Test
    void aStopwatchMeasuresTheTimeSinceItStarted()
        throws Exception
    {
        final Stopwatch stopwatch = Stopwatch.start();

        Thread.sleep(PAUSE_MILLIS);

        final double elapsed = stopwatch.elapsedSeconds();
        assertTrue(elapsed >= PAUSE_MILLIS / 1000.0, "elapsed: " + elapsed);
    }

    @Test
    void aStopwatchKeepsCounting()
        throws Exception
    {
        final Stopwatch stopwatch = Stopwatch.start();
        final double first = stopwatch.elapsedSeconds();

        Thread.sleep(PAUSE_MILLIS);

        assertTrue(stopwatch.elapsedSeconds() > first);
    }
}
