package transitWeatherProject.app;

import com.google.common.base.Preconditions;
import java.nio.file.Path;
import transitWeatherProject.app.exceptions.BatchSizeNotANumberException;
import transitWeatherProject.app.exceptions.MissingArgumentValueException;
import transitWeatherProject.app.exceptions.NonPositiveBatchSizeException;
import transitWeatherProject.app.exceptions.UnknownArgumentException;

final class LoaderArgumentParser {

    static final String USAGE = "Usage: LoaderMain [--data-dir data] [--db TransitWeather.db]"
            + " [--reset] [--batch-size 50000]";

    private final String[] args;
    private int position;
    private Path dataDir = LoaderOptions.DEFAULT_DATA_DIR;
    private Path database = LoaderOptions.DEFAULT_DATABASE;
    private boolean reset;
    private int batchSize = LoaderOptions.DEFAULT_BATCH_SIZE;

    private LoaderArgumentParser(String[] args) {
        Preconditions.checkNotNull(args, "LoaderArgumentParser: args must not be null");
        this.args = args;
    }

    /**
     * @throws UnknownArgumentException if an argument isn't a known option
     * @throws MissingArgumentValueException if an option that needs a value is the last argument
     * @throws BatchSizeNotANumberException if the batch size isn't a whole number
     * @throws NonPositiveBatchSizeException if the batch size is zero or negative
     */
    static LoaderOptions parse(String[] args)
            throws UnknownArgumentException, MissingArgumentValueException, BatchSizeNotANumberException,
            NonPositiveBatchSizeException {
        return new LoaderArgumentParser(args).parseAll();
    }

    private LoaderOptions parseAll()
            throws UnknownArgumentException, MissingArgumentValueException, BatchSizeNotANumberException,
            NonPositiveBatchSizeException {
        for (position = 0; position < args.length; position++) {
            if (isHelpFlag(args[position])) {
                return options(true);
            }
            parseOption(args[position]);
        }
        return options(false);
    }

    private static boolean isHelpFlag(String arg) {
        return arg.equals("-h") || arg.equals("--help");
    }

    private void parseOption(String flag)
            throws UnknownArgumentException, MissingArgumentValueException, BatchSizeNotANumberException,
            NonPositiveBatchSizeException {
        switch (flag) {
            case "--data-dir" -> dataDir = Path.of(nextValue());
            case "--db" -> database = Path.of(nextValue());
            case "--reset" -> reset = true;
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

    private LoaderOptions options(boolean helpRequested) {
        return new LoaderOptions(dataDir, database, reset, batchSize, helpRequested);
    }
}
