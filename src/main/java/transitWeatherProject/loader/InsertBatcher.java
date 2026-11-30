package transitWeatherProject.loader;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A parameterized {@code INSERT} for one table, sent in JDBC batches.
 *
 * <p>The column list is checked against the table's columns before the statement
 * is built, and values are only ever bound as parameters, never written into SQL.
 *
 * <p>Duplicates are matched on the table's declared primary key and nothing else
 * ({@code ON CONFLICT (<primary key>) DO NOTHING}): a row whose key already exists
 * is skipped and the existing row is kept as it is. So re-running over the same
 * files, or adding a new year to an existing database, is safe. Any other
 * constraint failure (NOT NULL, CHECK, UNIQUE, FOREIGN KEY) still raises an error.
 * When a batch fails, it's rolled back to a savepoint and retried row by row, so
 * only the offending rows are rejected and reported.
 */
public final class InsertBatcher implements AutoCloseable {

    private final Connection connection;
    private final TableStats stats;
    private final int columnCount;
    private final PreparedStatement statement;
    private final List<Object[]> rows = new ArrayList<>();
    private final List<String> origins = new ArrayList<>();

    public InsertBatcher(Connection connection, TableSchema table, List<String> columns, TableStats stats)
            throws SQLException {
        this.connection = connection;
        this.stats = stats;
        this.columnCount = columns.size();
        List<String> quoted = new ArrayList<>(columns.size());
        for (String column : columns) {
            if (!table.columns.contains(column)) {
                throw new LoadException("Table " + table.name + " has no column " + column);
            }
            quoted.add(TableSchema.quote(column));
        }
        this.statement = connection.prepareStatement(sql(table, columns, quoted));
    }

    /** {@code INSERT ... ON CONFLICT (<primary key>) DO NOTHING}. */
    static String sql(TableSchema table, List<String> columns, List<String> quoted) {
        if (table.primaryKey.isEmpty()) {
            throw new LoadException("Table " + table.name + " has no primary key to match duplicates on.");
        }
        List<String> key = new ArrayList<>();
        for (String column : table.primaryKey) {
            key.add(TableSchema.quote(column));
        }
        return "INSERT INTO " + TableSchema.quote(table.name) + " (" + String.join(", ", quoted)
                + ") VALUES (" + String.join(", ", Collections.nCopies(columns.size(), "?"))
                + ") ON CONFLICT (" + String.join(", ", key) + ") DO NOTHING";
    }

    /** Queues one row. {@code origin} ({@code file:line}) identifies it in the report if rejected. */
    public void add(Object[] values, String origin) throws SQLException {
        if (values.length != columnCount) {
            throw new IllegalArgumentException("expected " + columnCount + " values, got " + values.length);
        }
        bind(values);
        statement.addBatch();
        rows.add(values);
        origins.add(origin);
    }

    public int pending() {
        return rows.size();
    }

    /** Sends the queued rows inside the caller's transaction. */
    public void flush() throws SQLException {
        if (rows.isEmpty()) {
            return;
        }
        try (Statement st = connection.createStatement()) {
            st.execute("SAVEPOINT batch");
            try {
                count(statement.executeBatch());
            } catch (SQLException batchFailure) {
                statement.clearBatch();
                st.execute("ROLLBACK TO batch");
                insertOneByOne();
            }
            st.execute("RELEASE batch");
        }
        rows.clear();
        origins.clear();
    }

    private void insertOneByOne() throws SQLException {
        for (int i = 0; i < rows.size(); i++) {
            bind(rows.get(i));
            try {
                int changed = statement.executeUpdate();
                if (changed > 0) {
                    stats.inserted += changed;
                } else {
                    stats.skippedExisting++;
                }
            } catch (SQLException rowFailure) {
                stats.reject(reason(rowFailure), origins.get(i));
            }
        }
    }

    private void count(int[] counts) {
        for (int count : counts) {
            if (count > 0) {
                stats.inserted += count;
            } else {
                stats.skippedExisting++;
            }
        }
    }

    private void bind(Object[] values) throws SQLException {
        for (int i = 0; i < values.length; i++) {
            statement.setObject(i + 1, values[i]);
        }
    }

    /**
     * SQLite's own message without the driver's prefix. The driver reports
     * "[SQLITE_CONSTRAINT_NOTNULL] A NOT NULL constraint failed (NOT NULL constraint failed: T.c)";
     * this returns "NOT NULL constraint failed: T.c". A CHECK message keeps its expression's
     * parentheses.
     */
    static String reason(SQLException e) {
        String message = String.valueOf(e.getMessage());
        int code = message.startsWith("[") ? message.indexOf(']') : -1;
        int open = message.indexOf(" (", Math.max(code, 0));
        if (code >= 0 && open >= 0 && message.endsWith(")")) {
            return message.substring(open + 2, message.length() - 1);
        }
        return message;
    }

    @Override
    public void close() throws SQLException {
        statement.close();
    }
}
