package transitWeatherProject.persistence.sqlite;

import com.google.common.base.Preconditions;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

final class SqlStatements {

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

    public static void executeScript(Connection connection, String script) throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.executeUpdate(script);
        }
    }

    public static void executeOutsideTransaction(Connection connection, String... statements)
            throws SQLException {
        Preconditions.checkState(connection.getAutoCommit(),
                "SqlStatements.executeOutsideTransaction: no transaction may be open");
        execute(connection, statements);
    }

    public static boolean returnsAnyRow(Connection connection, String query) throws SQLException {
        try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery(query)) {
            return rs.next();
        }
    }
}
