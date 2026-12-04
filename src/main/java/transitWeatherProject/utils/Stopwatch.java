package transitWeatherProject.utils;

/**
 * Measures how long something takes.
 */
public final class Stopwatch {

    private final long startedNanos = System.nanoTime();

    // Starts measuring from now.
    private Stopwatch() {
    }

    /**
     * Starts a stopwatch.
     *
     * @return the stopwatch, measuring from now
     */
    public static Stopwatch start() {
        return new Stopwatch();
    }

    /**
     * @return the seconds since the stopwatch started
     */
    public double elapsedSeconds() {
        return (System.nanoTime() - startedNanos) / 1e9;
    }
}
