package transitWeatherProject.app;

import transitWeatherProject.utils.Stopwatch;

/**
 * Command-line entry point for populating the database from the pipeline's
 * {@code data/db/} files.
 *
 * <p>Without {@code --reset}, rows already in the database are kept and only rows
 * with a new primary key are added, so new months or academic years can be loaded
 * into an existing database.
 */
public final class LoaderMain {

    private static final int EXIT_LOAD_FAILED = 1;
    private static final int EXIT_BAD_ARGUMENTS = 2;

    private LoaderMain() {
    }

    public static void main(String[] args) {
        LoaderOptions options;
        try {
            options = LoaderArgumentParser.parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println("Error: " + e.getMessage());
            System.err.println(LoaderArgumentParser.USAGE);
            System.exit(EXIT_BAD_ARGUMENTS);
            return;
        }
        if (options.helpRequested()) {
            System.err.println(LoaderArgumentParser.USAGE);
            return;
        }
        runLoad(options);
    }

    private static void runLoad(LoaderOptions options) {
        Stopwatch stopwatch = Stopwatch.start();
        try {
            new LoadCommand(System.out).run(options);
        } catch (Exception e) {
            System.err.println("Load failed: " + e.getMessage());
            System.exit(EXIT_LOAD_FAILED);
        }
        System.out.printf("Finished in %.1f s.%n", stopwatch.elapsedSeconds());
    }
}
