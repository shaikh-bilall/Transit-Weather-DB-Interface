package transitWeatherProject.app;

import java.nio.file.Path;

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
        this.args = args;
    }

    static LoaderOptions parse(String[] args) {
        return new LoaderArgumentParser(args).parseAll();
    }

    private LoaderOptions parseAll() {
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

    private void parseOption(String flag) {
        switch (flag) {
            case "--data-dir" -> dataDir = Path.of(nextValue(flag));
            case "--db" -> database = Path.of(nextValue(flag));
            case "--reset" -> reset = true;
            case "--batch-size" -> batchSize = positiveInt(flag, nextValue(flag));
            default -> throw new IllegalArgumentException("Unknown argument: " + flag);
        }
    }

    private String nextValue(String flag) {
        position++;
        if (position >= args.length) {
            throw new IllegalArgumentException(flag + " needs a value.");
        }
        return args[position];
    }

    private static int positiveInt(String flag, String value) {
        int parsed = Integer.parseInt(value);
        if (parsed < 1) {
            throw new IllegalArgumentException(flag + " must be positive.");
        }
        return parsed;
    }

    private LoaderOptions options(boolean helpRequested) {
        return new LoaderOptions(dataDir, database, reset, batchSize, helpRequested);
    }
}
