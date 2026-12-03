package transitWeatherProject.config;

import com.google.common.base.Preconditions;

import java.nio.file.Path;
import java.util.Optional;

/**
 * How the application is set up for one run: where the pipeline's files are, which
 * database to use, and how many rows a load writes per batch.
 *
 * @param dataDir           the folder that holds the pipeline's files
 * @param sqliteDatabase    the local SQLite database file, if one is used instead of SQL Server
 * @param sqlServerSettings the file that describes the SQL Server database
 * @param batchSize         the number of rows a load writes per batch
 * @param helpRequested     {@code true} if the usage was asked for instead of a run
 */
public record Options(
    Path dataDir,
    Optional<Path> sqliteDatabase,
    Path sqlServerSettings,
    int batchSize,
    boolean helpRequested
) {

    /**
     * The data folder used when none is given.
     */
    public static final Path DEFAULT_DATA_DIR = Path.of("data");
    /**
     * The SQL Server settings file used when none is given.
     */
    public static final Path DEFAULT_SQLSERVER_SETTINGS = Path.of("sqlserver.properties");
    /**
     * The batch size used when none is given.
     */
    public static final int DEFAULT_BATCH_SIZE = 50_000;

    /**
     * Stores the options of one run.
     *
     * @param dataDir           the folder that holds the pipeline's files
     * @param sqliteDatabase    the local SQLite database file, if one is used instead of SQL Server
     * @param sqlServerSettings the file that describes the SQL Server database
     * @param batchSize         the number of rows a load writes per batch
     * @param helpRequested     {@code true} if the usage was asked for instead of a run
     */
    public Options {
        checkOptions(
            dataDir,
            sqliteDatabase,
            sqlServerSettings,
            batchSize
        );
    }

    // Checks that every path is given and the batch size is positive.
    private static void checkOptions(
        final Path dataDir,
        final Optional<Path> sqliteDatabase,
        final Path sqlServerSettings,
        final int batchSize
    ) {
        Preconditions.checkNotNull(
            dataDir,
            "Options: dataDir must not be null"
        );
        Preconditions.checkNotNull(
            sqliteDatabase,
            "Options: sqliteDatabase must not be null"
        );
        Preconditions.checkNotNull(
            sqlServerSettings,
            "Options: sqlServerSettings must not be null"
        );
        Preconditions.checkArgument(
            batchSize > 0,
            "Options: batchSize must be positive"
        );
    }
}
