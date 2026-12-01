package transitWeatherProject.loader;

import static transitWeatherProject.utils.SqlIdentifiers.literal;
import static transitWeatherProject.utils.SqlIdentifiers.quote;

import com.google.common.base.Preconditions;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import transitWeatherProject.schema.ForeignKey;
import transitWeatherProject.schema.TableSchema;
import transitWeatherProject.utils.SqlStatements;
import transitWeatherProject.utils.Transactions;

/**
 * Deletes every row that breaks a primary or foreign key, wherever it came from
 * (this load or an earlier one), and records it in the table's stats.
 *
 * <p>Tables are processed parents first, so a child is checked against parents that
 * are already clean, and a deleted parent's children are deleted in turn. Primary-key
 * duplicates can't exist, since the PRIMARY KEY constraint rejects them.
 */
final class IntegrityChecker {

    private final Connection connection;
    private final ViolationRemover remover;

    IntegrityChecker(Connection connection) {
        Preconditions.checkNotNull(connection, "IntegrityChecker: connection must not be null");
        this.connection = connection;
        this.remover = new ViolationRemover(connection);
    }

    // fixme: foreign keys are switched off so that a referenced parent row can be deleted.
    void removeViolations(List<TableSchema> tables, Map<String, TableStats> stats) throws SQLException {
        Preconditions.checkNotNull(tables, "IntegrityChecker.removeViolations: tables must not be null");
        Preconditions.checkNotNull(stats, "IntegrityChecker.removeViolations: stats must not be null");
        Map<String, TableSchema> byName = indexByName(tables);
        SqlStatements.executeOutsideTransaction(connection, "PRAGMA foreign_keys = OFF");
        try {
            for (TableSchema table : tables) {
                TableStats tableStats = stats.computeIfAbsent(table.name, TableStats::new);
                Transactions.inTransaction(connection, () -> cleanTable(table, tableStats, byName));
            }
        } finally {
            SqlStatements.executeOutsideTransaction(connection, "PRAGMA foreign_keys = ON");
        }
    }

    private static Map<String, TableSchema> indexByName(List<TableSchema> tables) {
        Map<String, TableSchema> byName = new LinkedHashMap<>();
        for (TableSchema table : tables) {
            byName.put(table.name, table);
        }
        return byName;
    }

    private void cleanTable(TableSchema table, TableStats stats, Map<String, TableSchema> byName)
            throws SQLException {
        removeNullKeys(table, stats);
        if (hasForeignKeyViolations(table)) {
            removeOrphans(table, stats, byName);
            requireNoForeignKeyViolations(table);
        }
    }

    private void removeNullKeys(TableSchema table, TableStats stats) throws SQLException {
        for (String column : table.nullableKey) {
            remover.deleteWhere(table, stats, ViolationReasons.nullPrimaryKey(table, column),
                    quote(column) + " IS NULL");
        }
    }

    private void removeOrphans(TableSchema table, TableStats stats, Map<String, TableSchema> byName)
            throws SQLException {
        for (ForeignKey fk : table.foreignKeys) {
            remover.deleteWhere(table, stats, ViolationReasons.foreignKey(table, fk),
                    OrphanCondition.of(table, fk, byName.get(fk.parent())));
        }
    }

    private boolean hasForeignKeyViolations(TableSchema table) throws SQLException {
        return !table.foreignKeys.isEmpty() && SqlStatements.returnsAnyRow(connection,
                "SELECT 1 FROM pragma_foreign_key_check(" + literal(table.name) + ") LIMIT 1");
    }

    private void requireNoForeignKeyViolations(TableSchema table) throws SQLException {
        Preconditions.checkState(!hasForeignKeyViolations(table),
                "IntegrityChecker.cleanTable: no orphaned rows may remain after removing them");
    }
}
