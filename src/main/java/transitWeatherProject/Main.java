package transitWeatherProject;

import transitWeatherProject.app.Application;
import transitWeatherProject.app.TransitWeatherApplication;
import transitWeatherProject.config.Options;
import transitWeatherProject.config.OptionsParser;
import transitWeatherProject.config.SqlServerSettings;
import transitWeatherProject.config.exceptions.BatchSizeNotANumberException;
import transitWeatherProject.config.exceptions.ConflictingDatabaseOptionsException;
import transitWeatherProject.config.exceptions.InvalidPathArgumentException;
import transitWeatherProject.config.exceptions.MissingArgumentValueException;
import transitWeatherProject.config.exceptions.MissingSqlServerSettingException;
import transitWeatherProject.config.exceptions.NonPositiveBatchSizeException;
import transitWeatherProject.config.exceptions.UnknownArgumentException;
import transitWeatherProject.config.exceptions.UnreadableSqlServerSettingsException;
import transitWeatherProject.logic.TransitWeatherLoadLogic;
import transitWeatherProject.logic.TransitWeatherQueryLogic;
import transitWeatherProject.persistence.Database;
import transitWeatherProject.persistence.Persistence;
import transitWeatherProject.persistence.mssql.MssqlDatabase;
import transitWeatherProject.persistence.sqlite.SqliteDatabase;
import transitWeatherProject.ui.TerminalUi;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.sql.SQLException;

/**
 * Starts the application.
 */
public final class Main {

    private static final int ROW_LIMIT = 25;

    private static final int EXIT_STOPPED = 1;
    private static final int EXIT_BAD_ARGUMENTS = 2;

    // Prevents instantiation.
    private Main() {
    }

    /**
     * Starts the application with the given command-line arguments.
     *
     * @param args the command-line arguments
     */
    public static void main(
        final String[] args
    ) {
        Options options = null;
        try {
            options = OptionsParser.parse(args);
        } catch (UnknownArgumentException e) {
            exitWithUsage("Unknown argument.");
        } catch (MissingArgumentValueException e) {
            exitWithUsage("An option is missing its value.");
        } catch (BatchSizeNotANumberException e) {
            exitWithUsage("--batch-size must be a whole number.");
        } catch (NonPositiveBatchSizeException e) {
            exitWithUsage("--batch-size must be positive.");
        } catch (InvalidPathArgumentException e) {
            exitWithUsage("--data-dir, --db and --sqlserver must be valid paths.");
        } catch (ConflictingDatabaseOptionsException e) {
            exitWithUsage("Use either --db or --sqlserver, not both.");
        }

        if (options != null) {
            if (options.helpRequested()) {
                System.out.println(OptionsParser.USAGE);
            } else if (!run(options)) {
                System.exit(EXIT_STOPPED);
            }
        }
    }

    // Opens the database, builds each layer on top of it and runs the interface,
    // telling whether the run ended normally.
    private static boolean run(
        final Options options
    ) {
        boolean finished = false;
        try (Database database = open(options)) {
            Persistence.use(database);
            final Application app = new TransitWeatherApplication(
                new TransitWeatherQueryLogic(ROW_LIMIT),
                new TransitWeatherLoadLogic(options.dataDir(), options.batchSize())
            );
            final BufferedReader in = new BufferedReader(
                new InputStreamReader(System.in, Charset.defaultCharset())
            );
            finished = new TerminalUi(app, in, System.out, describe(options)).run();
        } catch (UnreadableSqlServerSettingsException e) {
            TerminalUi.startupFailure(
                System.err,
                options.sqlServerSettings() + " couldn't be read. Create it as the README describes,"
                + " or use --db FILE for a local SQLite database."
            );
        } catch (MissingSqlServerSettingException e) {
            TerminalUi.startupFailure(
                System.err,
                options.sqlServerSettings() + " must set server, database, user and password."
            );
        } catch (SQLException e) {
            TerminalUi.startupFailure(System.err, "The database couldn't be opened: " + e.getMessage());
        } catch (IOException e) {
            TerminalUi.startupFailure(System.err, "Input couldn't be read: " + e.getMessage());
        }
        return finished;
    }

    // Names the database the options choose, as the interface's header shows it.
    private static String describe(
        final Options options
    ) {
        return options.sqliteDatabase()
            .map(file -> "SQLite " + file)
            .orElse("SQL Server via " + options.sqlServerSettings());
    }

    // Opens the SQLite file if one was given, or else the SQL Server database the settings file describes.
    private static Database open(
        final Options options
    )
        throws SQLException,
        IOException,
        UnreadableSqlServerSettingsException,
        MissingSqlServerSettingException
    {
        final Database database;
        if (options.sqliteDatabase().isPresent()) {
            database = SqliteDatabase.open(options.sqliteDatabase().get());
        } else {
            final SqlServerSettings settings = SqlServerSettings.read(options.sqlServerSettings());
            database = MssqlDatabase.open(
                settings.server(),
                settings.database(),
                settings.user(),
                settings.password()
            );
        }
        return database;
    }

    // Reports a problem with the arguments, shows the usage and exits.
    private static void exitWithUsage(
        final String problem
    ) {
        TerminalUi.startupFailure(System.err, problem);
        System.err.println(OptionsParser.USAGE);
        System.exit(EXIT_BAD_ARGUMENTS);
    }
}
