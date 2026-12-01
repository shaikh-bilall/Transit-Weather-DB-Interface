package transitWeatherProject.persistence.sqlite;

import static transitWeatherProject.persistence.sqlite.SqlIdentifiers.literal;

import com.google.common.base.Preconditions;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import transitWeatherProject.logic.domain.BatchOutcome;
import transitWeatherProject.logic.domain.ForeignKey;
import transitWeatherProject.logic.domain.InsertBatch;
import transitWeatherProject.logic.domain.RejectedRow;
import transitWeatherProject.logic.domain.RemovedRows;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.persistence.RowStore;

/**
 * Values are only ever bound as parameters, never written into SQL.
 *
 * <p>Duplicates are matched on the table's declared primary key and nothing else, so
 * re-running over the same files, or adding a new year to an existing database, is
 * safe. When a batch fails, it's retried row by row, so only the offending rows are
 * rejected and reported.
 */
final class SqliteRowStore implements RowStore {

    private final Connection connection;
    private final ViolationRemover remover;

    SqliteRowStore(Connection connection) {
        Preconditions.checkNotNull(connection, "SqliteRowStore: connection must not be null");
        this.connection = connection;
        this.remover = new ViolationRemover(connection);
    }

    @Override
    public void startBulkLoad() throws SQLException {
        BulkLoadSettings.enable(connection);
    }

    @Override
    public void finishBulkLoad() throws SQLException {
        BulkLoadSettings.disable(connection);
    }

    @Override
    public BatchOutcome save(InsertBatch batch) throws SQLException {
        Preconditions.checkNotNull(batch, "SqliteRowStore.save: batch must not be null");
        Preconditions.checkState(connection.getAutoCommit(), "SqliteRowStore.save: no transaction may be open");
        Outcome outcome = new Outcome();
        try (PreparedStatement statement = connection.prepareStatement(
                InsertSql.skippingExistingKeys(batch.table(), batch.columns()))) {
            Transactions.inTransaction(connection, () -> executeBatchOrRetryRowByRow(statement, batch, outcome));
        }
        return outcome.toBatchOutcome();
    }

    @Override
    public void beginForeignKeyCleanup() throws SQLException {
        Preconditions.checkState(connection.getAutoCommit(),
                "SqliteRowStore.beginForeignKeyCleanup: no transaction may be open");
        connection.setAutoCommit(false);
        SqlStatements.execute(connection, "PRAGMA defer_foreign_keys = ON");
    }

    @Override
    public boolean hasForeignKeyViolations(TableSchema table) throws SQLException {
        Preconditions.checkNotNull(table, "SqliteRowStore.hasForeignKeyViolations: table must not be null");
        return !table.foreignKeys.isEmpty() && SqlStatements.returnsAnyRow(connection,
                "SELECT 1 FROM pragma_foreign_key_check(" + literal(table.name) + ") LIMIT 1");
    }

    @Override
    public RemovedRows removeOrphans(TableSchema child, ForeignKey foreignKey, TableSchema parent)
            throws SQLException {
        return remover.deleteWhere(child, OrphanCondition.of(child, foreignKey, parent));
    }

    @Override
    public void commitForeignKeyCleanup() throws SQLException {
        connection.commit();
        connection.setAutoCommit(true);
    }

    @Override
    public void rollbackForeignKeyCleanup() throws SQLException {
        try {
            connection.rollback();
        } finally {
            connection.setAutoCommit(true);
        }
    }

    private void executeBatchOrRetryRowByRow(PreparedStatement statement, InsertBatch batch, Outcome outcome)
            throws SQLException {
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

    private static void insertOneByOne(PreparedStatement statement, InsertBatch batch, Outcome outcome)
            throws SQLException {
        for (int i = 0; i < batch.size(); i++) {
            bind(statement, batch.rows().get(i));
            try {
                outcome.countWrite(statement.executeUpdate());
            } catch (SQLException rowFailure) {
                outcome.rejected.add(new RejectedRow(SqliteMessages.withoutDriverPrefix(rowFailure),
                        batch.origins().get(i)));
            }
        }
    }

    private static void bind(PreparedStatement statement, Object[] values) throws SQLException {
        for (int i = 0; i < values.length; i++) {
            statement.setObject(i + 1, values[i]);
        }
    }

    private static final class Outcome {
        private long inserted;
        private long alreadyPresent;
        private final List<RejectedRow> rejected = new ArrayList<>();

        void countWrite(int rowsChanged) {
            if (rowsChanged > 0) {
                inserted += rowsChanged;
            } else {
                alreadyPresent++;
            }
        }

        void reset() {
            inserted = 0;
            alreadyPresent = 0;
            rejected.clear();
        }

        BatchOutcome toBatchOutcome() {
            return new BatchOutcome(inserted, alreadyPresent, rejected);
        }
    }
}
