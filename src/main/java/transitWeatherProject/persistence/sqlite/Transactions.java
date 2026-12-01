package transitWeatherProject.persistence.sqlite;

import java.sql.Connection;
import java.sql.SQLException;

final class Transactions {

    @FunctionalInterface
    public interface SqlWork {
        void run() throws SQLException;
    }

    private Transactions() {
    }

    public static void inTransaction(Connection connection, SqlWork work) throws SQLException {
        boolean autoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            work.run();
            connection.commit();
        } catch (SQLException | RuntimeException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(autoCommit);
        }
    }
}
