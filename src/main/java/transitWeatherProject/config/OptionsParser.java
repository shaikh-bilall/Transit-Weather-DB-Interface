package transitWeatherProject.config;

import com.google.common.base.Preconditions;

import transitWeatherProject.config.exceptions.BatchSizeNotANumberException;
import transitWeatherProject.config.exceptions.ConflictingDatabaseOptionsException;
import transitWeatherProject.config.exceptions.InvalidPathArgumentException;
import transitWeatherProject.config.exceptions.MissingArgumentValueException;
import transitWeatherProject.config.exceptions.NonPositiveBatchSizeException;
import transitWeatherProject.config.exceptions.UnknownArgumentException;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Turns the command-line arguments into the {@link Options} of one run.
 */
public final class OptionsParser {

    /**
     * The command-line usage.
     */
    public static final String USAGE = "Usage: java -jar Transit-Weather-DB-Interface.jar"
        + " [--sqlserver sqlserver.properties | --db TransitWeather.db]"
        + " [--data-dir data] [--batch-size 50000]";

    private final String[] args;
    private int position;
    private Path dataDir = Options.DEFAULT_DATA_DIR;
    private Optional<Path> sqliteDatabase = Optional.empty();
    private Optional<Path> sqlServerSettings = Optional.empty();
    private int batchSize = Options.DEFAULT_BATCH_SIZE;

    // Holds the arguments of one parse.
    private OptionsParser(
        final String[] args
    ) {
        Preconditions.checkNotNull(
            args,
            "OptionsParser: args must not be null"
        );

        this.args = args;
    }

    /**
     * Parses the command-line arguments of one run.
     *
     * @param args the command-line arguments
     * @return the options they describe
     * @throws UnknownArgumentException if an argument isn't a known option
     * @throws MissingArgumentValueException if an option that needs a value is the last argument
     * @throws BatchSizeNotANumberException if the batch size isn't a whole number
     * @throws NonPositiveBatchSizeException if the batch size is zero or negative
     * @throws InvalidPathArgumentException if the data folder, database file or settings file
     * isn't a valid path
     * @throws ConflictingDatabaseOptionsException if both --db and --sqlserver are given
     */
    public static Options parse(
        final String[] args
    )
        throws UnknownArgumentException,
        MissingArgumentValueException,
        BatchSizeNotANumberException,
        NonPositiveBatchSizeException,
        InvalidPathArgumentException,
        ConflictingDatabaseOptionsException
    {
        return new OptionsParser(args).parseAll();
    }

    // Parses every argument into the options of this run.
    private Options parseAll()
        throws UnknownArgumentException,
        MissingArgumentValueException,
        BatchSizeNotANumberException,
        NonPositiveBatchSizeException,
        InvalidPathArgumentException,
        ConflictingDatabaseOptionsException
    {
        boolean helpRequested = false;
        position = 0;
        while (
            !helpRequested &&
            position < args.length
        ) {
            if (isHelpFlag(args[position])) {
                helpRequested = true;
            } else {
                parseOption(args[position]);
            }
            position++;
        }

        if (
            !helpRequested &&
            sqliteDatabase.isPresent() &&
            sqlServerSettings.isPresent()
        ) {
            throw new ConflictingDatabaseOptionsException();
        }

        return options(helpRequested);
    }

    // Tells whether an argument asks for the usage.
    private static boolean isHelpFlag(
        final String arg
    ) {
        return arg.equals("-h") || arg.equals("--help");
    }

    // Records the value of one option.
    private void parseOption(
        final String flag
    )
        throws UnknownArgumentException,
        MissingArgumentValueException,
        BatchSizeNotANumberException,
        NonPositiveBatchSizeException,
        InvalidPathArgumentException
    {
        switch (flag) {
            case "--data-dir" -> dataDir = path(nextValue());
            case "--db" -> sqliteDatabase = Optional.of(path(nextValue()));
            case "--sqlserver" -> sqlServerSettings = Optional.of(path(nextValue()));
            case "--batch-size" -> batchSize = positiveInt(nextValue());
            default -> throw new UnknownArgumentException();
        }
    }

    // Returns the value that follows an option.
    private String nextValue()
        throws MissingArgumentValueException
    {
        position++;
        if (position >= args.length) {
            throw new MissingArgumentValueException();
        }

        return args[position];
    }

    // Reads an argument as a path.
    private static Path path(
        final String value
    )
        throws InvalidPathArgumentException
    {
        final Path path;
        try {
            path = Path.of(value);
        } catch (InvalidPathException notAPath) {
            throw new InvalidPathArgumentException();
        }
        return path;
    }

    // Reads an argument as a batch size.
    private static int positiveInt(
        final String value
    )
        throws BatchSizeNotANumberException,
        NonPositiveBatchSizeException
    {
        final int parsed;
        try {
            parsed = Integer.parseInt(value);
        } catch (NumberFormatException notANumber) {
            throw new BatchSizeNotANumberException();
        }
        if (parsed < 1) {
            throw new NonPositiveBatchSizeException();
        }

        return parsed;
    }

    // Builds the options from what has been parsed.
    private Options options(
        final boolean helpRequested
    ) {
        return new Options(
            dataDir,
            sqliteDatabase,
            sqlServerSettings.orElse(Options.DEFAULT_SQLSERVER_SETTINGS),
            batchSize,
            helpRequested
        );
    }
}
