package transitWeatherProject.persistence.mssql;

import static transitWeatherProject.persistence.mssql.MssqlIdentifiers.quote;
import static transitWeatherProject.persistence.mssql.MssqlIdentifiers.quoteAll;

import com.google.common.base.Preconditions;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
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
 * <p>Every primary key ignores duplicate keys, so a plain insert skips a row whose
 * key is already present and reports it as not inserted. When a batch fails, it's
 * retried row by row, so only the offending rows are rejected and reported.
 *
 * <p>SQL Server checks foreign keys on every statement and can't defer them. Foreign
 * keys are checked while loading, so a row whose parent is missing is rejected then.
 * The cleanup afterwards only finds violations if constraints were switched off; to
 * remove those, it switches checking off for its transaction and on again, checking
 * every row, before it commits.
 */
final class MssqlRowStore implements RowStore {

    private final Connection connection;
    private final MssqlSchemaNames names;
    private final Set<String> tables;
    private boolean constraintsOff;

    MssqlRowStore(Connection connection, MssqlSchemaNames names, Set<String> tables) {
        Preconditions.checkNotNull(connection, "MssqlRowStore: connection must not be null");
        Preconditions.checkNotNull(names, "MssqlRowStore: names must not be null");
        Preconditions.checkNotNull(tables, "MssqlRowStore: tables must not be null");
        this.connection = connection;
        this.names = names;
        this.tables = Set.copyOf(tables);
    }

    @Override
    public void startBulkLoad() {
    }

    @Override
    public void finishBulkLoad() {
    }

    @Override
    public BatchOutcome save(InsertBatch batch) throws SQLException {
        Preconditions.checkNotNull(batch, "MssqlRowStore.save: batch must not be null");
        Preconditions.checkState(connection.getAutoCommit(), "MssqlRowStore.save: no transaction may be open");
        Outcome outcome = new Outcome();
        try (PreparedStatement statement = connection.prepareStatement(insertSql(batch))) {
            connection.setAutoCommit(false);
            try {
                executeBatchOrRetryRowByRow(statement, batch, outcome);
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        }
        return outcome.toBatchOutcome();
    }

    @Override
    public void beginForeignKeyCleanup() throws SQLException {
        Preconditions.checkState(connection.getAutoCommit(),
                "MssqlRowStore.beginForeignKeyCleanup: no transaction may be open");
        connection.setAutoCommit(false);
        constraintsOff = false;
    }

    @Override
    public boolean hasForeignKeyViolations(TableSchema table) throws SQLException {
        Preconditions.checkNotNull(table, "MssqlRowStore.hasForeignKeyViolations: table must not be null");
        for (ForeignKey foreignKey : table.foreignKeys) {
            String sql = "SELECT TOP 1 1 FROM " + names.table(table.name) + " WHERE "
                    + orphanCondition(table, foreignKey, foreignKey.parentColumns());
            try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery(sql)) {
                if (rs.next()) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public RemovedRows removeOrphans(TableSchema child, ForeignKey foreignKey, TableSchema parent)
            throws SQLException {
        Preconditions.checkNotNull(parent, "MssqlRowStore.removeOrphans: parent must not be null");
        String from = " FROM " + names.table(child.name) + " WHERE "
                + orphanCondition(child, foreignKey, foreignKey.referencedColumns(parent));
        try (Statement st = connection.createStatement()) {
            List<String> samples = sampleKeys(st, child, from);
            if (samples.isEmpty()) {
                return new RemovedRows(0, List.of());
            }
            switchConstraintsOff(st);
            return new RemovedRows(st.executeUpdate("DELETE" + from), samples);
        }
    }

    @Override
    public void commitForeignKeyCleanup() throws SQLException {
        try {
            if (constraintsOff) {
                try (Statement st = connection.createStatement()) {
                    for (String table : tables) {
                        st.execute("ALTER TABLE " + names.table(table) + " WITH CHECK CHECK CONSTRAINT ALL");
                    }
                }
            }
            connection.commit();
        } catch (SQLException | RuntimeException e) {
            connection.rollback();
            throw e;
        } finally {
            constraintsOff = false;
            connection.setAutoCommit(true);
        }
    }

    @Override
    public void rollbackForeignKeyCleanup() throws SQLException {
        try {
            connection.rollback();
        } finally {
            constraintsOff = false;
            connection.setAutoCommit(true);
        }
    }

    private void switchConstraintsOff(Statement st) throws SQLException {
        if (constraintsOff) {
            return;
        }
        for (String table : tables) {
            st.execute("ALTER TABLE " + names.table(table) + " NOCHECK CONSTRAINT ALL");
        }
        constraintsOff = true;
    }

    private String insertSql(InsertBatch batch) {
        return "INSERT INTO " + names.table(batch.table().name) + " (" + quoteAll(batch.columns()) + ") VALUES ("
                + String.join(", ", Collections.nCopies(batch.columns().size(), "?")) + ")";
    }

    /**
     * Rows whose foreign key has every column set but no matching parent row. A
     * foreign key with a null column isn't checked. A table is named with its schema
     * after FROM, and its columns by the table's name alone.
     */
    private String orphanCondition(TableSchema child, ForeignKey foreignKey, List<String> parentColumns) {
        Preconditions.checkArgument(parentColumns.size() == foreignKey.columns().size(),
                "MssqlRowStore.orphanCondition: one parent column per foreign-key column");
        String childTable = quote(child.name);
        String parentTable = quote(foreignKey.parent());
        List<String> notNull = new ArrayList<>();
        List<String> matches = new ArrayList<>();
        for (int i = 0; i < foreignKey.columns().size(); i++) {
            String childColumn = childTable + "." + quote(foreignKey.columns().get(i));
            notNull.add(childColumn + " IS NOT NULL");
            matches.add(parentTable + "." + quote(parentColumns.get(i)) + " = " + childColumn);
        }
        return String.join(" AND ", notNull) + " AND NOT EXISTS (SELECT 1 FROM " + names.table(foreignKey.parent())
                + " WHERE "
                + String.join(" AND ", matches) + ")";
    }

    private static List<String> sampleKeys(Statement st, TableSchema table, String from) throws SQLException {
        List<String> samples = new ArrayList<>();
        String query = "SELECT TOP " + RemovedRows.SAMPLE_KEYS + " " + quoteAll(table.primaryKey) + from;
        try (ResultSet rs = st.executeQuery(query)) {
            while (rs.next()) {
                List<String> values = new ArrayList<>();
                for (int i = 1; i <= table.primaryKey.size(); i++) {
                    values.add(String.valueOf(rs.getString(i)));
                }
                samples.add(values.size() == 1 ? values.getFirst() : "(" + String.join(", ", values) + ")");
            }
        }
        return samples;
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
                outcome.rejected.add(new RejectedRow(String.valueOf(rowFailure.getMessage()),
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
