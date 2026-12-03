package transitWeatherProject.persistence.mssql;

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
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static transitWeatherProject.persistence.mssql.MssqlIdentifiers.quote;
import static transitWeatherProject.persistence.mssql.MssqlIdentifiers.quoteAll;

/**
 * The {@link RowStore} of a SQL Server database.
 */
final class MssqlRowStore implements RowStore {

    private final Connection connection;
    private final MssqlSchemaNames names;
    private final Set<String> tables;
    private boolean constraintsOff;

    /**
     * Starts a row store over one connection.
     *
     * @param connection the session's connection
     * @param names      the schema that holds the application's tables
     * @param tables     the names of the application's tables
     */
    MssqlRowStore(
        final Connection connection,
        final MssqlSchemaNames names,
        final Set<String> tables
    ) {
        checkMssqlRowStore(
            connection,
            names,
            tables
        );

        this.connection = connection;
        this.names = names;
        this.tables = Set.copyOf(tables);
    }

    /**
     * Prepares the database for a bulk load.
     */
    @Override
    public void startBulkLoad() {
    }

    /**
     * Returns the database to normal use after a bulk load.
     */
    @Override
    public void finishBulkLoad() {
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
            "MssqlRowStore.save: batch must not be null"
        );
        Preconditions.checkState(
            connection.getAutoCommit(),
            "MssqlRowStore.save: no transaction may be open"
        );

        final Outcome outcome = new Outcome();
        try (PreparedStatement statement = connection.prepareStatement(insertSql(batch))) {
            connection.setAutoCommit(false);
            try {
                executeBatchOrRetryRowByRow(statement, batch, outcome);
                connection.commit();
            } catch (
                SQLException |
                RuntimeException e
            ) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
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
            "MssqlRowStore.beginForeignKeyCleanup: no transaction may be open"
        );

        connection.setAutoCommit(false);
        constraintsOff = false;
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
            "MssqlRowStore.hasForeignKeyViolations: table must not be null"
        );

        boolean hasViolations = false;
        int i = 0;
        while (
            !hasViolations &&
            i < table.foreignKeys.size()
        ) {
            final ForeignKey foreignKey = table.foreignKeys.get(i);
            final String sql = "SELECT TOP 1 1 FROM " + names.table(table.name) + " WHERE "
                + orphanCondition(table, foreignKey, foreignKey.parentColumns());
            try (
                Statement st = connection.createStatement();
                ResultSet rs = st.executeQuery(sql)
            ) {
                hasViolations = rs.next();
            }
            i++;
        }
        return hasViolations;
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
        Preconditions.checkNotNull(
            parent,
            "MssqlRowStore.removeOrphans: parent must not be null"
        );

        final String from = " FROM " + names.table(child.name) + " WHERE "
            + orphanCondition(child, foreignKey, foreignKey.referencedColumns(parent));
        final RemovedRows removed;
        try (Statement st = connection.createStatement()) {
            final List<String> samples = sampleKeys(st, child, from);
            if (samples.isEmpty()) {
                removed = new RemovedRows(0, List.of());
            } else {
                switchConstraintsOff(st);
                removed = new RemovedRows(st.executeUpdate("DELETE" + from), samples);
            }
        }
        return removed;
    }

    /**
     * Keeps every removal since the cleanup started.
     */
    @Override
    public void commitForeignKeyCleanup()
        throws SQLException
    {
        try {
            if (constraintsOff) {
                try (Statement st = connection.createStatement()) {
                    for (String table : tables) {
                        st.execute("ALTER TABLE " + names.table(table) + " WITH CHECK CHECK CONSTRAINT ALL");
                    }
                }
            }
            connection.commit();
        } catch (
            SQLException |
            RuntimeException e
        ) {
            connection.rollback();
            throw e;
        } finally {
            constraintsOff = false;
            connection.setAutoCommit(true);
        }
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
            constraintsOff = false;
            connection.setAutoCommit(true);
        }
    }

    // Checks that the connection, schema and tables are given.
    private static void checkMssqlRowStore(
        final Connection connection,
        final MssqlSchemaNames names,
        final Set<String> tables
    ) {
        Preconditions.checkNotNull(
            connection,
            "MssqlRowStore: connection must not be null"
        );
        Preconditions.checkNotNull(
            names,
            "MssqlRowStore: names must not be null"
        );
        Preconditions.checkNotNull(
            tables,
            "MssqlRowStore: tables must not be null"
        );
    }

    // Stops checking foreign keys until the cleanup commits.
    private void switchConstraintsOff(
        final Statement st
    )
        throws SQLException
    {
        if (!constraintsOff) {
            for (String table : tables) {
                st.execute("ALTER TABLE " + names.table(table) + " NOCHECK CONSTRAINT ALL");
            }
            constraintsOff = true;
        }
    }

    // Returns the statement that inserts one row of the batch.
    private String insertSql(
        final InsertBatch batch
    ) {
        return "INSERT INTO " + names.table(batch.table().name)
            + " (" + quoteAll(batch.columns()) + ") VALUES ("
            + String.join(", ", Collections.nCopies(batch.columns().size(), "?")) + ")";
    }

    // Returns the condition that matches a child table's rows with no parent row for a foreign key.
    private String orphanCondition(
        final TableSchema child,
        final ForeignKey foreignKey,
        final List<String> parentColumns
    ) {
        Preconditions.checkArgument(
            parentColumns.size() == foreignKey.columns().size(),
            "MssqlRowStore.orphanCondition: one parent column per foreign-key column"
        );

        final String childTable = quote(child.name);
        final String parentTable = quote(foreignKey.parent());
        final List<String> notNull = new ArrayList<>();
        final List<String> matches = new ArrayList<>();
        for (int i = 0; i < foreignKey.columns().size(); i++) {
            final String childColumn = childTable + "." + quote(foreignKey.columns().get(i));
            notNull.add(childColumn + " IS NOT NULL");
            matches.add(parentTable + "." + quote(parentColumns.get(i)) + " = " + childColumn);
        }

        return String.join(" AND ", notNull)
            + " AND NOT EXISTS (SELECT 1 FROM " + names.table(foreignKey.parent())
            + " WHERE "
            + String.join(" AND ", matches) + ")";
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
        final String query = "SELECT TOP " + RemovedRows.SAMPLE_KEYS + " "
            + quoteAll(table.primaryKey) + from;
        try (ResultSet rs = st.executeQuery(query)) {
            while (rs.next()) {
                final List<String> values = new ArrayList<>();
                for (int i = 1; i <= table.primaryKey.size(); i++) {
                    values.add(String.valueOf(rs.getString(i)));
                }
                samples.add(
                    (values.size() == 1) ? values.getFirst() : "(" + String.join(", ", values) + ")"
                );
            }
        }
        return samples;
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
                    String.valueOf(rowFailure.getMessage()),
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
