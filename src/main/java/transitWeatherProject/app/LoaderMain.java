package transitWeatherProject.app;

import java.util.Optional;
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
        Optional<LoaderOptions> options = new ArgumentReader(System.err).read(args);
        if (options.isEmpty()) {
            System.exit(EXIT_BAD_ARGUMENTS);
            return;
        }
        if (options.get().helpRequested()) {
            System.err.println(LoaderArgumentParser.USAGE);
            return;
        }
        runLoad(options.get());
    }

    private static void runLoad(LoaderOptions options) {
        Stopwatch stopwatch = Stopwatch.start();
        if (!new LoadRunner(System.out, System.err).run(options)) {
            System.exit(EXIT_LOAD_FAILED);
            return;
        }
        System.out.printf("Finished in %.1f s.%n", stopwatch.elapsedSeconds());
    }
}
