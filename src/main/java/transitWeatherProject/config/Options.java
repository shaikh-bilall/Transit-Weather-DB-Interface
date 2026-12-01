package transitWeatherProject.config;

import com.google.common.base.Preconditions;
import java.nio.file.Path;

/**
 * How the application is set up for one run: where the pipeline's files are, which
 * database file to use, and how many rows a load writes per batch.
 */
public record Options(Path dataDir, Path database, int batchSize, boolean helpRequested) {

    public static final Path DEFAULT_DATA_DIR = Path.of("data");
    public static final Path DEFAULT_DATABASE = Path.of("TransitWeather.db");
    public static final int DEFAULT_BATCH_SIZE = 50_000;

    public Options {
        checkOptions(dataDir, database, batchSize);
    }

    private static void checkOptions(Path dataDir, Path database, int batchSize) {
        Preconditions.checkNotNull(dataDir, "Options: dataDir must not be null");
        Preconditions.checkNotNull(database, "Options: database must not be null");
        Preconditions.checkArgument(batchSize > 0, "Options: batchSize must be positive");
    }
}
