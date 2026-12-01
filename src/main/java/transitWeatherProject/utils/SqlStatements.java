package transitWeatherProject.utils;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

public final class SqlStatements {

    private SqlStatements() {
    }

    public static void execute(Connection connection, String... statements) throws SQLException {
        execute(connection, List.of(statements));
    }

    public static void execute(Connection connection, List<String> statements) throws SQLException {
        try (Statement st = connection.createStatement()) {
            for (String sql : statements) {
                st.execute(sql);
            }
        }
    }

    // fixme: SQLite can't change some pragmas inside a transaction, so auto-commit is
    //  forced on first, which commits whatever transaction is open.
    public static void executeOutsideTransaction(Connection connection, String... statements)
            throws SQLException {
        connection.setAutoCommit(true);
        execute(connection, statements);
    }

    public static boolean returnsAnyRow(Connection connection, String query) throws SQLException {
        try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery(query)) {
            return rs.next();
        }
    }
}
