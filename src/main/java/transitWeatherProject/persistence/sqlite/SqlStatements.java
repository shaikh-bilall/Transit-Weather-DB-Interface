package transitWeatherProject.persistence.sqlite;

import com.google.common.base.Preconditions;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * Runs SQL that takes no parameters.
 */
final class SqlStatements {

    // Prevents instantiation.
    private SqlStatements() {
    }

    /**
     * Runs statements in order.
     *
     * @param connection the session's connection
     * @param statements the statements
     */
    public static void execute(
        final Connection connection,
        final String... statements
    )
        throws SQLException
    {
        execute(connection, List.of(statements));
    }

    /**
     * Runs statements in order.
     *
     * @param connection the session's connection
     * @param statements the statements
     */
    public static void execute(
        final Connection connection,
        final List<String> statements
    )
        throws SQLException
    {
        try (Statement st = connection.createStatement()) {
            for (String sql : statements) {
                st.execute(sql);
            }
        }
    }

    /**
     * Runs a script of several statements.
     *
     * @param connection the session's connection
     * @param script     the script
     */
    public static void executeScript(
        final Connection connection,
        final String script
    )
        throws SQLException
    {
        try (Statement st = connection.createStatement()) {
            st.executeUpdate(script);
        }
    }

    /**
     * Runs statements in order, which must not be part of a transaction.
     *
     * @param connection the session's connection
     * @param statements the statements
     */
    public static void executeOutsideTransaction(
        final Connection connection,
        final String... statements
    )
        throws SQLException
    {
        Preconditions.checkState(
            connection.getAutoCommit(),
            "SqlStatements.executeOutsideTransaction: no transaction may be open"
        );

        execute(connection, statements);
    }

    /**
     * Tells whether a query returns any row.
     *
     * @param connection the session's connection
     * @param query      the query
     * @return {@code true} if it returns a row
     */
    public static boolean returnsAnyRow(
        final Connection connection,
        final String query
    )
        throws SQLException
    {
        final boolean returnsAnyRow;
        try (
            Statement st = connection.createStatement();
            ResultSet rs = st.executeQuery(query)
        ) {
            returnsAnyRow = rs.next();
        }
        return returnsAnyRow;
    }
}
