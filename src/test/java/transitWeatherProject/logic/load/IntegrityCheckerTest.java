package transitWeatherProject.logic.load;

import org.junit.jupiter.api.Test;

import transitWeatherProject.logic.domain.BatchOutcome;
import transitWeatherProject.logic.domain.ForeignKey;
import transitWeatherProject.logic.domain.InsertBatch;
import transitWeatherProject.logic.domain.RemovedRows;
import transitWeatherProject.logic.domain.TableColumns;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.logic.domain.TableStats;
import transitWeatherProject.persistence.RowStore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Checks the integrity check against a stand-in for the database's rows.
 */
class IntegrityCheckerTest {

    private static final TableSchema STOPS = table("BusStop");
    private static final TableSchema ROUTES = table("BusRoute");
    private static final TableSchema STOPPED_AT = table("StoppedAt", "BusStop");
    private static final TableSchema PERFORMANCE = table("Performance", "BusRoute");

    // A table with one key column that references the given parent, if any.
    private static TableSchema table(
        final String name,
        final String... parents
    ) {
        final List<ForeignKey> foreignKeys = new ArrayList<>();
        for (String parent : parents) {
            foreignKeys.add(new ForeignKey(parent, List.of(parent + "Id"), List.of()));
        }
        return new TableSchema(
            name,
            new TableColumns(List.of("Id"), Set.of("Id"), List.of("Id")),
            foreignKeys
        );
    }

    // Stands in for the database's rows: some tables have orphaned rows until they're removed.
    private static final class OrphanedRows implements RowStore {

        private final Map<String, RemovedRows> orphans = new HashMap<>();
        private final Set<String> cleaned = new HashSet<>();

        // Gives a table orphaned rows, which are removed in one go.
        OrphanedRows with(
            final TableSchema table,
            final RemovedRows removed
        ) {
            orphans.put(table.name, removed);
            return this;
        }

        // Tells whether a table still has orphaned rows.
        boolean stillOrphaned(
            final TableSchema table
        ) {
            return orphans.containsKey(table.name) && !cleaned.contains(table.name);
        }

        @Override
        public void startBulkLoad() {
        }

        @Override
        public void finishBulkLoad() {
        }

        @Override
        public BatchOutcome save(
            final InsertBatch batch
        ) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void beginForeignKeyCleanup() {
        }

        @Override
        public boolean hasForeignKeyViolations(
            final TableSchema table
        ) {
            return stillOrphaned(table);
        }

        @Override
        public RemovedRows removeOrphans(
            final TableSchema child,
            final ForeignKey foreignKey,
            final TableSchema parent
        ) {
            final RemovedRows removed = (stillOrphaned(child))
                ? orphans.get(child.name)
                : new RemovedRows(0, List.of());
            cleaned.add(child.name);
            return removed;
        }

        @Override
        public void commitForeignKeyCleanup() {
        }

        @Override
        public void rollbackForeignKeyCleanup() {
        }
    }

    // Returns empty counts for each table, by table name.
    private static Map<String, TableStats> emptyStats(
        final List<TableSchema> tables
    ) {
        final Map<String, TableStats> stats = new LinkedHashMap<>();
        for (TableSchema table : tables) {
            stats.put(table.name, new TableStats(table.name));
        }
        return stats;
    }

    // ---------- removing orphaned rows ----------

    @Test
    void removesTheOrphanedRowsOfEveryTable()
        throws Exception
    {
        final List<TableSchema> tables = List.of(STOPS, ROUTES, STOPPED_AT, PERFORMANCE);
        final OrphanedRows rows = new OrphanedRows()
            .with(STOPPED_AT, new RemovedRows(2, List.of("(11, 10001)", "(11, 10002)")))
            .with(PERFORMANCE, new RemovedRows(1, List.of("(24, 10001)")));

        new IntegrityChecker(rows).removeViolations(tables, emptyStats(tables));

        assertFalse(rows.stillOrphaned(STOPPED_AT));
        assertFalse(rows.stillOrphaned(PERFORMANCE));
    }

    @Test
    void recordsTheRemovedRowsInTheirTablesCounts()
        throws Exception
    {
        final List<TableSchema> tables = List.of(STOPS, STOPPED_AT);
        final Map<String, TableStats> stats = emptyStats(tables);
        final OrphanedRows rows = new OrphanedRows()
            .with(STOPPED_AT, new RemovedRows(2, List.of("(11, 10001)", "(11, 10002)")));

        new IntegrityChecker(rows).removeViolations(tables, stats);

        final TableStats stoppedAt = stats.get("StoppedAt");
        assertEquals(2, stoppedAt.removed().total());
        final String reason = stoppedAt.removed().byReason().keySet().iterator().next();
        assertEquals(Set.of("(11, 10001)", "(11, 10002)"), Set.copyOf(stoppedAt.removed().samples(reason)));
    }

    @Test
    void recordsNothingForTablesWhoseReferencesHold()
        throws Exception
    {
        final List<TableSchema> tables = List.of(STOPS, ROUTES, STOPPED_AT, PERFORMANCE);
        final Map<String, TableStats> stats = emptyStats(tables);
        final OrphanedRows rows = new OrphanedRows()
            .with(STOPPED_AT, new RemovedRows(2, List.of("(11, 10001)", "(11, 10002)")));

        new IntegrityChecker(rows).removeViolations(tables, stats);

        assertEquals(0, stats.get("BusStop").removed().total());
        assertEquals(0, stats.get("BusRoute").removed().total());
        assertEquals(0, stats.get("Performance").removed().total());
    }
}
