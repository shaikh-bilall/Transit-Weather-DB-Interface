package transitWeatherProject.config;

import com.google.common.base.Preconditions;
import java.nio.file.Path;
import java.util.Optional;

/**
 * How the application is set up for one run: where the pipeline's files are, which
 * database to use, and how many rows a load writes per batch. The database is a
 * local SQLite file unless a SQL Server settings file is given.
 */
public record Options(Path dataDir, Path database, Optional<Path> sqlServerSettings, int batchSize,
                      boolean helpRequested) {

    public static final Path DEFAULT_DATA_DIR = Path.of("data");
    public static final Path DEFAULT_DATABASE = Path.of("TransitWeather.db");
    public static final int DEFAULT_BATCH_SIZE = 50_000;

    public Options {
        checkOptions(dataDir, database, sqlServerSettings, batchSize);
    }

    private static void checkOptions(Path dataDir, Path database, Optional<Path> sqlServerSettings, int batchSize) {
        Preconditions.checkNotNull(dataDir, "Options: dataDir must not be null");
        Preconditions.checkNotNull(database, "Options: database must not be null");
        Preconditions.checkNotNull(sqlServerSettings, "Options: sqlServerSettings must not be null");
        Preconditions.checkArgument(batchSize > 0, "Options: batchSize must be positive");
    }
}
