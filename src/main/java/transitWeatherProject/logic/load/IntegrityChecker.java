package transitWeatherProject.logic.load;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.ForeignKey;
import transitWeatherProject.logic.domain.RemovedRows;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.logic.domain.TableStats;
import transitWeatherProject.persistence.RowStore;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Removes every row whose references don't hold, and records it in its table's counts.
 */
public final class IntegrityChecker {

    private final RowStore rows;

    /**
     * Starts a checker over the database's rows.
     *
     * @param rows the database's rows
     */
    public IntegrityChecker(
        final RowStore rows
    ) {
        Preconditions.checkNotNull(
            rows,
            "IntegrityChecker: rows must not be null"
        );

        this.rows = rows;
    }

    /**
     * Removes every row whose references don't hold, in all the given tables.
     *
     * @param tables the tables to check, parents first
     * @param stats  the counts of each table, by table name
     */
    public void removeViolations(
        final List<TableSchema> tables,
        final Map<String, TableStats> stats
    )
        throws SQLException
    {
        Preconditions.checkNotNull(
            tables,
            "IntegrityChecker.removeViolations: tables must not be null"
        );
        Preconditions.checkNotNull(
            stats,
            "IntegrityChecker.removeViolations: stats must not be null"
        );

        final Map<String, TableSchema> byName = indexByName(tables);
        rows.beginForeignKeyCleanup();
        try {
            for (TableSchema table : tables) {
                cleanTable(table, stats.computeIfAbsent(table.name, TableStats::new), byName);
            }
            rows.commitForeignKeyCleanup();
        } catch (
            SQLException |
            RuntimeException e
        ) {
            rows.rollbackForeignKeyCleanup();
            throw e;
        }
    }

    // Returns the tables by name.
    private static Map<String, TableSchema> indexByName(
        final List<TableSchema> tables
    ) {
        final Map<String, TableSchema> byName = new LinkedHashMap<>();
        for (TableSchema table : tables) {
            byName.put(table.name, table);
        }
        return byName;
    }

    // Removes the rows of one table whose references don't hold.
    private void cleanTable(
        final TableSchema table,
        final TableStats stats,
        final Map<String, TableSchema> byName
    )
        throws SQLException
    {
        if (rows.hasForeignKeyViolations(table)) {
            removeOrphans(table, stats, byName);
            Preconditions.checkState(
                !rows.hasForeignKeyViolations(table),
                "IntegrityChecker.cleanTable: no orphaned rows may remain after removing them"
            );
        }
    }

    // Removes the rows of one table that break each of its foreign keys, and counts them.
    private void removeOrphans(
        final TableSchema table,
        final TableStats stats,
        final Map<String, TableSchema> byName
    )
        throws SQLException
    {
        for (ForeignKey foreignKey : table.foreignKeys) {
            final TableSchema parent = byName.get(foreignKey.parent());
            final RemovedRows removed = rows.removeOrphans(table, foreignKey, parent);
            if (removed.count() > 0) {
                stats.removed().add(
                    ViolationReasons.foreignKey(table, foreignKey),
                    removed.count(),
                    removed.sampleKeys()
                );
            }
        }
    }
}
