package transitWeatherProject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.sql.SQLException;
import transitWeatherProject.app.Application;
import transitWeatherProject.app.TransitWeatherApplication;
import transitWeatherProject.config.Options;
import transitWeatherProject.config.OptionsParser;
import transitWeatherProject.config.exceptions.BatchSizeNotANumberException;
import transitWeatherProject.config.exceptions.InvalidPathArgumentException;
import transitWeatherProject.config.exceptions.MissingArgumentValueException;
import transitWeatherProject.config.exceptions.NonPositiveBatchSizeException;
import transitWeatherProject.config.exceptions.UnknownArgumentException;
import transitWeatherProject.logic.TransitWeatherLoadLogic;
import transitWeatherProject.logic.TransitWeatherQueryLogic;
import transitWeatherProject.persistence.Database;
import transitWeatherProject.persistence.Persistence;
import transitWeatherProject.persistence.sqlite.SqliteDatabase;
import transitWeatherProject.ui.TerminalUi;

/**
 * Starts the application. This is the one place that knows which database is in
 * use: it opens it, registers it, and builds each layer on top of the one below.
 */
public final class Main {

    private static final int ROW_LIMIT = 25;

    private static final int EXIT_STOPPED = 1;
    private static final int EXIT_BAD_ARGUMENTS = 2;

    private Main() {
    }

    public static void main(String[] args) {
        Options options;
        try {
            options = OptionsParser.parse(args);
        } catch (UnknownArgumentException e) {
            exitWithUsage("Unknown argument.");
            return;
        } catch (MissingArgumentValueException e) {
            exitWithUsage("An option is missing its value.");
            return;
        } catch (BatchSizeNotANumberException e) {
            exitWithUsage("--batch-size must be a whole number.");
            return;
        } catch (NonPositiveBatchSizeException e) {
            exitWithUsage("--batch-size must be positive.");
            return;
        } catch (InvalidPathArgumentException e) {
            exitWithUsage("--data-dir and --db must be valid paths.");
            return;
        }
        if (options.helpRequested()) {
            System.out.println(OptionsParser.USAGE);
            return;
        }
        if (!run(options)) {
            System.exit(EXIT_STOPPED);
        }
    }

    private static boolean run(Options options) {
        try (Database database = SqliteDatabase.open(options.database())) {
            Persistence.use(database);
            Application app = new TransitWeatherApplication(new TransitWeatherQueryLogic(ROW_LIMIT),
                    new TransitWeatherLoadLogic(options.dataDir(), options.batchSize()));
            BufferedReader in = new BufferedReader(new InputStreamReader(System.in, Charset.defaultCharset()));
            return new TerminalUi(app, in, System.out).run();
        } catch (SQLException e) {
            System.err.println("The database couldn't be opened: " + e.getMessage());
        } catch (IOException e) {
            System.err.println("Input couldn't be read: " + e.getMessage());
        }
        return false;
    }

    private static void exitWithUsage(String problem) {
        System.err.println("Error: " + problem);
        System.err.println(OptionsParser.USAGE);
        System.exit(EXIT_BAD_ARGUMENTS);
    }
}
