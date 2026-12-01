package transitWeatherProject.loader;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.io.PrintStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import transitWeatherProject.csv.exceptions.DuplicateCsvColumnException;
import transitWeatherProject.csv.exceptions.MissingCsvHeaderException;
import transitWeatherProject.csv.exceptions.RowNarrowerThanHeaderException;
import transitWeatherProject.csv.exceptions.RowWiderThanHeaderException;
import transitWeatherProject.csv.exceptions.UnterminatedQuotedFieldException;
import transitWeatherProject.database.SchemaManager;
import transitWeatherProject.datafiles.TableFiles;
import transitWeatherProject.datafiles.exceptions.SingleFileAndMonthlyShardsException;
import transitWeatherProject.loader.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.loader.exceptions.TableWithoutPrimaryKeyException;
import transitWeatherProject.loader.exceptions.UnknownCsvColumnException;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.schema.SchemaReader;
import transitWeatherProject.schema.exceptions.ForeignKeyCycleException;
import transitWeatherProject.schema.exceptions.ForeignKeyToMissingTableException;
import transitWeatherProject.utils.SqlStatements;

/**
 * Populates the database from the pipeline's {@code data/db/} files.
 *
 * <p>Nothing here is specific to a table: the tables, their columns and their
 * foreign keys come from the database, so from {@code schema.sql}. The pipeline's
 * validators are responsible for the data matching the schema. The database's own
 * constraints are the safety net, and any row they reject is reported, not loaded.
 */
public final class DatabaseLoader {

    private final Connection connection;
    private final int batchSize;
    private final LoadProgress progress;
    private final Map<String, TableStats> stats = new LinkedHashMap<>();

    public DatabaseLoader(Connection connection, int batchSize, PrintStream out) {
        checkDatabaseLoader(connection, batchSize, out);
        this.connection = connection;
        this.batchSize = batchSize;
        this.progress = new LoadProgress(out);
    }

    public Map<String, TableStats> stats() {
        return stats;
    }

    /**
     * @throws ForeignKeyToMissingTableException if a foreign key references a table the database doesn't have
     * @throws ForeignKeyCycleException if the foreign keys form a cycle
     * @throws SingleFileAndMonthlyShardsException if a table has both a single file and monthly shards
     * @throws MissingCsvHeaderException if a file has no header row
     * @throws DuplicateCsvColumnException if a file's header names a column twice
     * @throws UnterminatedQuotedFieldException if a file ends inside a quoted field
     * @throws RowWiderThanHeaderException if a row has more fields than its header
     * @throws RowNarrowerThanHeaderException if a row has fewer fields than its header
     * @throws UnknownCsvColumnException if a file has a column its table doesn't have
     * @throws MissingRequiredCsvColumnException if a file lacks a column its table requires
     * @throws TableWithoutPrimaryKeyException if a table with files has no primary key
     */
    public void load(TableFiles files)
            throws SQLException, IOException, ForeignKeyToMissingTableException, ForeignKeyCycleException,
            SingleFileAndMonthlyShardsException, MissingCsvHeaderException, DuplicateCsvColumnException,
            UnterminatedQuotedFieldException, RowWiderThanHeaderException, RowNarrowerThanHeaderException,
            UnknownCsvColumnException, MissingRequiredCsvColumnException, TableWithoutPrimaryKeyException {
        Preconditions.checkNotNull(files, "DatabaseLoader.load: files must not be null");
        List<TableSchema> tables = SchemaReader.readParentsFirst(connection);
        Preconditions.checkState(!tables.isEmpty(), "DatabaseLoader.load: the schema must exist");
        Preconditions.checkState(connection.getAutoCommit(), "DatabaseLoader.load: no transaction may be open");
        BulkLoadSettings.enable(connection);
        try {
            loadTables(tables, files);
            removeForeignKeyViolations(tables);
            buildIndexes();
        } finally {
            BulkLoadSettings.disable(connection);
        }
    }

    private static void checkDatabaseLoader(Connection connection, int batchSize, PrintStream out) {
        Preconditions.checkNotNull(connection, "DatabaseLoader: connection must not be null");
        Preconditions.checkArgument(batchSize > 0, "DatabaseLoader: batchSize must be positive");
        Preconditions.checkNotNull(out, "DatabaseLoader: out must not be null");
    }

    private void loadTables(List<TableSchema> tables, TableFiles files)
            throws SQLException, IOException, SingleFileAndMonthlyShardsException, MissingCsvHeaderException,
            DuplicateCsvColumnException, UnterminatedQuotedFieldException, RowWiderThanHeaderException,
            RowNarrowerThanHeaderException, UnknownCsvColumnException, MissingRequiredCsvColumnException,
            TableWithoutPrimaryKeyException {
        TableLoader tableLoader = new TableLoader(connection, batchSize, progress);
        connection.setAutoCommit(false);
        try {
            for (TableSchema table : tables) {
                stats.put(table.name, tableLoader.load(table, files.forTable(table.name)));
            }
        } catch (Exception e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    private void removeForeignKeyViolations(List<TableSchema> tables) throws SQLException {
        progress.stage("Checking foreign keys...");
        new IntegrityChecker(connection).removeViolations(tables, stats);
    }

    private void buildIndexes() throws SQLException, IOException {
        progress.stage("Building indexes...");
        SchemaManager.createIndexes(connection);
        SqlStatements.execute(connection, "ANALYZE");
    }
}
