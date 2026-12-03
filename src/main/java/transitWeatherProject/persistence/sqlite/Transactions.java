package transitWeatherProject.persistence.sqlite;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Runs work in one transaction.
 */
final class Transactions {

    /**
     * Work that runs in a transaction.
     */
    @FunctionalInterface
    public interface SqlWork {

        /**
         * Does the work.
         */
        void run()
            throws SQLException;
    }

    // Prevents instantiation.
    private Transactions() {
    }

    /**
     * Runs work in one transaction, keeping all of it or none of it.
     *
     * @param connection the session's connection
     * @param work       the work
     */
    public static void inTransaction(
        final Connection connection,
        final SqlWork work
    )
        throws SQLException
    {
        final boolean autoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            work.run();
            connection.commit();
        } catch (
            SQLException |
            RuntimeException e
        ) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(autoCommit);
        }
    }
}
