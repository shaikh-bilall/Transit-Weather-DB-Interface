package transitWeatherProject.loader;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.io.PrintStream;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import transitWeatherProject.csv.exceptions.DuplicateCsvColumnException;
import transitWeatherProject.csv.exceptions.MissingCsvHeaderException;
import transitWeatherProject.csv.exceptions.RowNarrowerThanHeaderException;
import transitWeatherProject.csv.exceptions.RowWiderThanHeaderException;
import transitWeatherProject.csv.exceptions.UnterminatedQuotedFieldException;
import transitWeatherProject.datafiles.TableFiles;
import transitWeatherProject.datafiles.exceptions.SingleFileAndMonthlyShardsException;
import transitWeatherProject.loader.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.loader.exceptions.TableWithoutPrimaryKeyException;
import transitWeatherProject.loader.exceptions.UnknownCsvColumnException;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.persistence.Database;
import transitWeatherProject.persistence.Persistence;
import transitWeatherProject.schema.DependencyOrder;
import transitWeatherProject.schema.exceptions.ForeignKeyCycleException;
import transitWeatherProject.schema.exceptions.ForeignKeyToMissingTableException;

/**
 * Populates the database from the pipeline's {@code data/db/} files.
 *
 * <p>Nothing here is specific to a table: the tables, their columns and their
 * foreign keys come from the database's catalogue. The pipeline's
 * validators are responsible for the data matching the schema. The database's own
 * constraints are the safety net, and any row they reject is reported, not loaded.
 */
public final class DatabaseLoader {

    private final Database database;
    private final int batchSize;
    private final LoadProgress progress;
    private final Map<String, TableStats> stats = new LinkedHashMap<>();

    public DatabaseLoader(int batchSize, PrintStream out) {
        checkDatabaseLoader(batchSize, out);
        this.database = Persistence.get();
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
        List<TableSchema> tables = DependencyOrder.parentsFirst(database.catalogue().tables());
        Preconditions.checkState(!tables.isEmpty(), "DatabaseLoader.load: the schema must exist");
        database.rows().startBulkLoad();
        try {
            loadTables(tables, files);
            removeForeignKeyViolations(tables);
            buildIndexes();
        } finally {
            database.rows().finishBulkLoad();
        }
    }

    private static void checkDatabaseLoader(int batchSize, PrintStream out) {
        Preconditions.checkArgument(batchSize > 0, "DatabaseLoader: batchSize must be positive");
        Preconditions.checkNotNull(out, "DatabaseLoader: out must not be null");
    }

    private void loadTables(List<TableSchema> tables, TableFiles files)
            throws SQLException, IOException, SingleFileAndMonthlyShardsException, MissingCsvHeaderException,
            DuplicateCsvColumnException, UnterminatedQuotedFieldException, RowWiderThanHeaderException,
            RowNarrowerThanHeaderException, UnknownCsvColumnException, MissingRequiredCsvColumnException,
            TableWithoutPrimaryKeyException {
        TableLoader tableLoader = new TableLoader(batchSize, progress);
        for (TableSchema table : tables) {
            stats.put(table.name, tableLoader.load(table, files.forTable(table.name)));
        }
    }

    private void removeForeignKeyViolations(List<TableSchema> tables) throws SQLException {
        progress.stage("Checking foreign keys...");
        new IntegrityChecker(database.rows()).removeViolations(tables, stats);
    }

    private void buildIndexes() throws SQLException, IOException {
        progress.stage("Building indexes...");
        database.schema().createIndexes();
        database.schema().updateStatistics();
    }
}
