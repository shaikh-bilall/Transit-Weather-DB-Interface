package transitWeatherProject.persistence.sqlite;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.BatchOutcome;
import transitWeatherProject.logic.domain.ForeignKey;
import transitWeatherProject.logic.domain.InsertBatch;
import transitWeatherProject.logic.domain.RejectedRow;
import transitWeatherProject.logic.domain.RemovedRows;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.persistence.RowStore;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static transitWeatherProject.persistence.sqlite.SqlIdentifiers.literal;

/**
 * The {@link RowStore} of a SQLite database.
 */
final class SqliteRowStore implements RowStore {

    private final Connection connection;
    private final ViolationRemover remover;

    /**
     * Starts a row store over one connection.
     *
     * @param connection the session's connection
     */
    SqliteRowStore(
        final Connection connection
    ) {
        checkSqliteRowStore(connection);

        this.connection = connection;
        this.remover = new ViolationRemover(connection);
    }

    /**
     * Prepares the database for a bulk load.
     */
    @Override
    public void startBulkLoad()
        throws SQLException
    {
        BulkLoadSettings.enable(connection);
    }

    /**
     * Returns the database to normal use after a bulk load.
     */
    @Override
    public void finishBulkLoad()
        throws SQLException
    {
        BulkLoadSettings.disable(connection);
    }

    /**
     * Saves one batch of rows.
     *
     * @param batch the rows
     * @return what happened to them
     */
    @Override
    public BatchOutcome save(
        final InsertBatch batch
    )
        throws SQLException
    {
        Preconditions.checkNotNull(
            batch,
            "SqliteRowStore.save: batch must not be null"
        );
        Preconditions.checkState(
            connection.getAutoCommit(),
            "SqliteRowStore.save: no transaction may be open"
        );

        final Outcome outcome = new Outcome();
        final String sql = InsertSql.skippingExistingKeys(batch.table(), batch.columns());
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            Transactions.inTransaction(
                connection,
                () -> executeBatchOrRetryRowByRow(statement, batch, outcome)
            );
        }

        return outcome.toBatchOutcome();
    }

    /**
     * Starts removing the rows that break a foreign key.
     */
    @Override
    public void beginForeignKeyCleanup()
        throws SQLException
    {
        Preconditions.checkState(
            connection.getAutoCommit(),
            "SqliteRowStore.beginForeignKeyCleanup: no transaction may be open"
        );

        connection.setAutoCommit(false);
        SqlStatements.execute(connection, "PRAGMA defer_foreign_keys = ON");
    }

    /**
     * Tells whether a table has rows that break a foreign key.
     *
     * @param table the table
     * @return {@code true} if it has such rows
     */
    @Override
    public boolean hasForeignKeyViolations(
        final TableSchema table
    )
        throws SQLException
    {
        Preconditions.checkNotNull(
            table,
            "SqliteRowStore.hasForeignKeyViolations: table must not be null"
        );

        return !table.foreignKeys.isEmpty() && SqlStatements.returnsAnyRow(
            connection,
            "SELECT 1 FROM pragma_foreign_key_check(" + literal(table.name) + ") LIMIT 1"
        );
    }

    /**
     * Removes the rows of a table that break one of its foreign keys.
     *
     * @param child      the table whose rows are removed
     * @param foreignKey the foreign key they break
     * @param parent     the table the foreign key references
     * @return how many rows were removed, with a few of their keys
     */
    @Override
    public RemovedRows removeOrphans(
        final TableSchema child,
        final ForeignKey foreignKey,
        final TableSchema parent
    )
        throws SQLException
    {
        return remover.deleteWhere(child, OrphanCondition.of(child, foreignKey, parent));
    }

    /**
     * Keeps every removal since the cleanup started.
     */
    @Override
    public void commitForeignKeyCleanup()
        throws SQLException
    {
        connection.commit();
        connection.setAutoCommit(true);
    }

    /**
     * Undoes every removal since the cleanup started.
     */
    @Override
    public void rollbackForeignKeyCleanup()
        throws SQLException
    {
        try {
            connection.rollback();
        } finally {
            connection.setAutoCommit(true);
        }
    }

    // Checks that the connection is given.
    private static void checkSqliteRowStore(
        final Connection connection
    ) {
        Preconditions.checkNotNull(
            connection,
            "SqliteRowStore: connection must not be null"
        );
    }

    // Saves the batch in one go, or row by row if that fails, so only the failing rows are rejected.
    private void executeBatchOrRetryRowByRow(
        final PreparedStatement statement,
        final InsertBatch batch,
        final Outcome outcome
    )
        throws SQLException
    {
        for (Object[] row : batch.rows()) {
            bind(statement, row);
            statement.addBatch();
        }
        try {
            for (int changed : statement.executeBatch()) {
                outcome.countWrite(changed);
            }
        } catch (SQLException batchFailure) {
            statement.clearBatch();
            connection.rollback();
            outcome.reset();
            insertOneByOne(statement, batch, outcome);
        }
    }

    // Saves the batch one row at a time, rejecting each row the database refuses.
    private static void insertOneByOne(
        final PreparedStatement statement,
        final InsertBatch batch,
        final Outcome outcome
    )
        throws SQLException
    {
        for (int i = 0; i < batch.size(); i++) {
            bind(statement, batch.rows().get(i));
            try {
                outcome.countWrite(statement.executeUpdate());
            } catch (SQLException rowFailure) {
                outcome.rejected.add(new RejectedRow(
                    SqliteMessages.withoutDriverPrefix(rowFailure),
                    batch.origins().get(i)
                ));
            }
        }
    }

    // Binds one row's values to the statement.
    private static void bind(
        final PreparedStatement statement,
        final Object[] values
    )
        throws SQLException
    {
        for (int i = 0; i < values.length; i++) {
            statement.setObject(i + 1, values[i]);
        }
    }

    // The counts of one batch as it is saved.
    private static final class Outcome {
        private long inserted;
        private long alreadyPresent;
        private final List<RejectedRow> rejected = new ArrayList<>();

        // Counts one write as inserted, or as already present if it changed nothing.
        void countWrite(
            final int rowsChanged
        ) {
            if (rowsChanged > 0) {
                inserted += rowsChanged;
            } else {
                alreadyPresent++;
            }
        }

        // Starts the counts again.
        void reset() {
            inserted = 0;
            alreadyPresent = 0;
            rejected.clear();
        }

        // Returns the counts as the batch's outcome.
        BatchOutcome toBatchOutcome() {
            return new BatchOutcome(inserted, alreadyPresent, rejected);
        }
    }
}
