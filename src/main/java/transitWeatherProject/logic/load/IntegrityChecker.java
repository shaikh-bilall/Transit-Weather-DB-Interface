package transitWeatherProject.logic.load;

import com.google.common.base.Preconditions;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import transitWeatherProject.logic.domain.ForeignKey;
import transitWeatherProject.logic.domain.RemovedRows;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.logic.domain.TableStats;
import transitWeatherProject.persistence.RowStore;

/**
 * Deletes every row that breaks a foreign key, wherever it came from (this load or an
 * earlier one), and records it in the table's stats.
 *
 * <p>Tables are processed parents first in one transaction whose foreign-key checks
 * wait until it commits, so a deleted parent's children are deleted in turn before
 * then. The commit fails if any row it orphaned is left behind.
 */
public final class IntegrityChecker {

    private final RowStore rows;

    public IntegrityChecker(RowStore rows) {
        Preconditions.checkNotNull(rows, "IntegrityChecker: rows must not be null");
        this.rows = rows;
    }

    public void removeViolations(List<TableSchema> tables, Map<String, TableStats> stats) throws SQLException {
        Preconditions.checkNotNull(tables, "IntegrityChecker.removeViolations: tables must not be null");
        Preconditions.checkNotNull(stats, "IntegrityChecker.removeViolations: stats must not be null");
        Map<String, TableSchema> byName = indexByName(tables);
        rows.beginForeignKeyCleanup();
        try {
            for (TableSchema table : tables) {
                cleanTable(table, stats.computeIfAbsent(table.name, TableStats::new), byName);
            }
            rows.commitForeignKeyCleanup();
        } catch (SQLException | RuntimeException e) {
            rows.rollbackForeignKeyCleanup();
            throw e;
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
        if (rows.hasForeignKeyViolations(table)) {
            removeOrphans(table, stats, byName);
            Preconditions.checkState(!rows.hasForeignKeyViolations(table),
                    "IntegrityChecker.cleanTable: no orphaned rows may remain after removing them");
        }
    }

    private void removeOrphans(TableSchema table, TableStats stats, Map<String, TableSchema> byName)
            throws SQLException {
        for (ForeignKey fk : table.foreignKeys) {
            RemovedRows removed = rows.removeOrphans(table, fk, byName.get(fk.parent()));
            if (removed.count() > 0) {
                stats.removed().add(ViolationReasons.foreignKey(table, fk), removed.count(), removed.sampleKeys());
            }
        }
    }
}
