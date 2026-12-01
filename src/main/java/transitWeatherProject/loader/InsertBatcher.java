package transitWeatherProject.loader;

import com.google.common.base.Preconditions;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import transitWeatherProject.loader.exceptions.TableWithoutPrimaryKeyException;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.utils.SqliteMessages;

/**
 * A parameterized insert for one table, sent in batches. Values are only ever bound
 * as parameters, never written into SQL.
 *
 * <p>Duplicates are matched on the table's declared primary key and nothing else: a
 * row whose key already exists is skipped and the existing row is kept as it is, so
 * re-running over the same files, or adding a new year to an existing database, is
 * safe. Any other constraint failure still counts as an error. When a batch fails,
 * it's retried row by row, so only the offending rows are rejected and reported.
 */
public final class InsertBatcher implements AutoCloseable {

    private final Connection connection;
    private final TableStats stats;
    private final int columnCount;
    private final PreparedStatement statement;
    private final List<Object[]> rows = new ArrayList<>();
    private final List<String> origins = new ArrayList<>();

    /**
     * @throws TableWithoutPrimaryKeyException if the table has no primary key
     */
    public InsertBatcher(Connection connection, TableSchema table, List<String> columns, TableStats stats)
            throws SQLException, TableWithoutPrimaryKeyException {
        checkInsertBatcher(connection, table, columns, stats);
        this.connection = connection;
        this.stats = stats;
        this.columnCount = columns.size();
        this.statement = connection.prepareStatement(InsertSql.skippingExistingKeys(table, columns));
    }

    public void add(Object[] values, String origin) throws SQLException {
        Preconditions.checkNotNull(values, "InsertBatcher.add: values must not be null");
        Preconditions.checkNotNull(origin, "InsertBatcher.add: origin must not be null");
        Preconditions.checkArgument(values.length == columnCount,
                "InsertBatcher.add: values must have one entry per column");
        bind(values);
        statement.addBatch();
        rows.add(values);
        origins.add(origin);
    }

    public int pending() {
        return rows.size();
    }

    public void flush() throws SQLException {
        if (rows.isEmpty()) {
            return;
        }
        try (Statement savepoint = connection.createStatement()) {
            savepoint.execute("SAVEPOINT batch");
            executeBatchOrRetryRowByRow(savepoint);
            savepoint.execute("RELEASE batch");
        }
        rows.clear();
        origins.clear();
    }

    private static void checkInsertBatcher(Connection connection, TableSchema table, List<String> columns,
                                           TableStats stats) {
        Preconditions.checkNotNull(connection, "InsertBatcher: connection must not be null");
        Preconditions.checkNotNull(table, "InsertBatcher: table must not be null");
        Preconditions.checkNotNull(columns, "InsertBatcher: columns must not be null");
        Preconditions.checkNotNull(stats, "InsertBatcher: stats must not be null");
        Preconditions.checkArgument(table.columns.containsAll(columns),
                "InsertBatcher: columns must all be in the table");
    }

    private void executeBatchOrRetryRowByRow(Statement savepoint) throws SQLException {
        try {
            for (int changed : statement.executeBatch()) {
                stats.countWrite(changed);
            }
        } catch (SQLException batchFailure) {
            statement.clearBatch();
            savepoint.execute("ROLLBACK TO batch");
            insertOneByOne();
        }
    }

    private void insertOneByOne() throws SQLException {
        for (int i = 0; i < rows.size(); i++) {
            bind(rows.get(i));
            try {
                stats.countWrite(statement.executeUpdate());
            } catch (SQLException rowFailure) {
                stats.rejected().add(SqliteMessages.withoutDriverPrefix(rowFailure), origins.get(i));
            }
        }
    }

    private void bind(Object[] values) throws SQLException {
        for (int i = 0; i < values.length; i++) {
            statement.setObject(i + 1, values[i]);
        }
    }

    @Override
    public void close() throws SQLException {
        statement.close();
    }
}
