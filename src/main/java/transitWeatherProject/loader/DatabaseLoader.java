package transitWeatherProject.loader;

import java.io.IOException;
import java.io.PrintStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import transitWeatherProject.database.SchemaManager;
import transitWeatherProject.datafiles.TableFiles;
import transitWeatherProject.exceptions.LoadException;
import transitWeatherProject.schema.SchemaReader;
import transitWeatherProject.schema.TableSchema;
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
        this.connection = connection;
        this.batchSize = batchSize;
        this.progress = new LoadProgress(out);
    }

    public Map<String, TableStats> stats() {
        return stats;
    }

    public void load(TableFiles files) throws SQLException, IOException {
        List<TableSchema> tables = requireTables();
        boolean autoCommit = connection.getAutoCommit();
        BulkLoadSettings.enable(connection);
        try {
            loadTables(tables, files);
            removeKeyViolations(tables);
            buildIndexes();
        } finally {
            BulkLoadSettings.disable(connection);
            connection.setAutoCommit(autoCommit);
        }
    }

    private List<TableSchema> requireTables() throws SQLException {
        List<TableSchema> tables = SchemaReader.readParentsFirst(connection);
        if (tables.isEmpty()) {
            throw new LoadException("The database has no tables. Create the schema first (--reset).");
        }
        return tables;
    }

    private void loadTables(List<TableSchema> tables, TableFiles files) throws SQLException, IOException {
        TableLoader tableLoader = new TableLoader(connection, batchSize, progress);
        connection.setAutoCommit(false);
        try {
            for (TableSchema table : tables) {
                stats.put(table.name, tableLoader.load(table, files.forTable(table.name)));
            }
        } catch (SQLException | IOException | RuntimeException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    private void removeKeyViolations(List<TableSchema> tables) throws SQLException {
        progress.stage("Checking primary and foreign keys...");
        new IntegrityChecker(connection).removeViolations(tables, stats);
    }

    private void buildIndexes() throws SQLException, IOException {
        progress.stage("Building indexes...");
        SchemaManager.createIndexes(connection);
        SqlStatements.execute(connection, "ANALYZE");
    }
}
