package transitWeatherProject.persistence.sqlite;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.RemovedRows;
import transitWeatherProject.logic.domain.TableSchema;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static transitWeatherProject.persistence.sqlite.SqlIdentifiers.quote;
import static transitWeatherProject.persistence.sqlite.SqlIdentifiers.quoteAll;

/**
 * Removes the rows that match a condition and keeps a few of their keys.
 */
final class ViolationRemover {

    private final Connection connection;

    /**
     * Starts a remover over one connection.
     *
     * @param connection the session's connection
     */
    ViolationRemover(
        final Connection connection
    ) {
        checkViolationRemover(connection);

        this.connection = connection;
    }

    /**
     * Removes a table's rows that match a condition.
     *
     * @param table     the table
     * @param condition the condition, as SQL
     * @return how many rows were removed, with a few of their keys
     */
    RemovedRows deleteWhere(
        final TableSchema table,
        final String condition
    )
        throws SQLException
    {
        final String from = " FROM " + quote(table.name) + " WHERE " + condition;
        final RemovedRows removed;
        try (Statement st = connection.createStatement()) {
            final List<String> samples = sampleKeys(st, table, from);
            if (samples.isEmpty()) {
                removed = new RemovedRows(0, List.of());
            } else {
                removed = new RemovedRows(st.executeUpdate("DELETE" + from), samples);
            }
        }
        return removed;
    }

    // Checks that the connection is given.
    private static void checkViolationRemover(
        final Connection connection
    ) {
        Preconditions.checkNotNull(
            connection,
            "ViolationRemover: connection must not be null"
        );
    }

    // Returns the primary keys of a few of the rows a condition matches.
    private static List<String> sampleKeys(
        final Statement st,
        final TableSchema table,
        final String from
    )
        throws SQLException
    {
        final List<String> samples = new ArrayList<>();
        final String query = "SELECT " + quoteAll(table.primaryKey) + from
            + " LIMIT " + RemovedRows.SAMPLE_KEYS;
        try (ResultSet rs = st.executeQuery(query)) {
            while (rs.next()) {
                samples.add(formatKey(rs, table.primaryKey.size()));
            }
        }
        return samples;
    }

    // Writes one row's primary key as text.
    private static String formatKey(
        final ResultSet rs,
        final int keyColumns
    )
        throws SQLException
    {
        final List<String> values = new ArrayList<>(keyColumns);
        for (int i = 1; i <= keyColumns; i++) {
            values.add(String.valueOf(rs.getString(i)));
        }
        return (values.size() == 1) ? values.get(0) : "(" + String.join(", ", values) + ")";
    }
}
