package transitWeatherProject.config;

import com.google.common.base.Preconditions;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Optional;
import transitWeatherProject.config.exceptions.BatchSizeNotANumberException;
import transitWeatherProject.config.exceptions.ConflictingDatabaseOptionsException;
import transitWeatherProject.config.exceptions.InvalidPathArgumentException;
import transitWeatherProject.config.exceptions.MissingArgumentValueException;
import transitWeatherProject.config.exceptions.NonPositiveBatchSizeException;
import transitWeatherProject.config.exceptions.UnknownArgumentException;

public final class OptionsParser {

    public static final String USAGE = "Usage: java -jar Transit-Weather-DB-Interface.jar"
            + " [--sqlserver sqlserver.properties | --db TransitWeather.db] [--data-dir data] [--batch-size 50000]";

    private final String[] args;
    private int position;
    private Path dataDir = Options.DEFAULT_DATA_DIR;
    private Optional<Path> sqliteDatabase = Optional.empty();
    private Optional<Path> sqlServerSettings = Optional.empty();
    private int batchSize = Options.DEFAULT_BATCH_SIZE;

    private OptionsParser(String[] args) {
        Preconditions.checkNotNull(args, "OptionsParser: args must not be null");
        this.args = args;
    }

    /**
     * @throws UnknownArgumentException if an argument isn't a known option
     * @throws MissingArgumentValueException if an option that needs a value is the last argument
     * @throws BatchSizeNotANumberException if the batch size isn't a whole number
     * @throws NonPositiveBatchSizeException if the batch size is zero or negative
     * @throws InvalidPathArgumentException if the data folder, database file or settings file isn't a valid path
     * @throws ConflictingDatabaseOptionsException if both --db and --sqlserver are given
     */
    public static Options parse(String[] args)
            throws UnknownArgumentException, MissingArgumentValueException, BatchSizeNotANumberException,
            NonPositiveBatchSizeException, InvalidPathArgumentException, ConflictingDatabaseOptionsException {
        return new OptionsParser(args).parseAll();
    }

    private Options parseAll()
            throws UnknownArgumentException, MissingArgumentValueException, BatchSizeNotANumberException,
            NonPositiveBatchSizeException, InvalidPathArgumentException, ConflictingDatabaseOptionsException {
        for (position = 0; position < args.length; position++) {
            if (isHelpFlag(args[position])) {
                return options(true);
            }
            parseOption(args[position]);
        }
        if (sqliteDatabase.isPresent() && sqlServerSettings.isPresent()) {
            throw new ConflictingDatabaseOptionsException();
        }
        return options(false);
    }

    private static boolean isHelpFlag(String arg) {
        return arg.equals("-h") || arg.equals("--help");
    }

    private void parseOption(String flag)
            throws UnknownArgumentException, MissingArgumentValueException, BatchSizeNotANumberException,
            NonPositiveBatchSizeException, InvalidPathArgumentException {
        switch (flag) {
            case "--data-dir" -> dataDir = path(nextValue());
            case "--db" -> sqliteDatabase = Optional.of(path(nextValue()));
            case "--sqlserver" -> sqlServerSettings = Optional.of(path(nextValue()));
            case "--batch-size" -> batchSize = positiveInt(nextValue());
            default -> throw new UnknownArgumentException();
        }
    }

    private String nextValue() throws MissingArgumentValueException {
        position++;
        if (position >= args.length) {
            throw new MissingArgumentValueException();
        }
        return args[position];
    }

    private static Path path(String value) throws InvalidPathArgumentException {
        try {
            return Path.of(value);
        } catch (InvalidPathException notAPath) {
            throw new InvalidPathArgumentException();
        }
    }

    private static int positiveInt(String value) throws BatchSizeNotANumberException, NonPositiveBatchSizeException {
        int parsed;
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

    private Options options(boolean helpRequested) {
        return new Options(dataDir, sqliteDatabase, sqlServerSettings.orElse(Options.DEFAULT_SQLSERVER_SETTINGS),
                batchSize, helpRequested);
    }
}
