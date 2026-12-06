package transitWeatherProject.persistence.sqlite;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import transitWeatherProject.TestUtils;
import transitWeatherProject.logic.domain.BatchOutcome;
import transitWeatherProject.logic.domain.ForeignKey;
import transitWeatherProject.logic.domain.InsertBatch;
import transitWeatherProject.logic.domain.RejectedRow;
import transitWeatherProject.logic.domain.RemovedRows;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.persistence.RowStore;

import java.nio.file.Path;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static transitWeatherProject.TestUtils.openDatabaseWithTables;

/**
 * Saves rows and removes orphaned rows in a fresh SQLite database.
 */
class SqliteRowStoreTest {

    private static final List<String> NEIGHBORHOOD_COLUMNS = List.of("Name", "NeighborhoodID", "Polygon");

    @TempDir
    Path dir;
    SqliteDatabase database;
    RowStore rows;

    @BeforeEach
    void setUp()
        throws Exception
    {
        database = openDatabaseWithTables(dir);
        rows = database.rows();
    }

    @AfterEach
    void tearDown()
        throws Exception
    {
        database.close();
    }

    // Returns the shape of one table, as the database describes it.
    private TableSchema table(
        final String name
    )
        throws Exception
    {
        return database.catalogue().tables().stream()
            .filter(table -> table.name.equals(name))
            .findFirst()
            .orElseThrow();
    }

    // Returns the number a query counts.
    private long count(
        final String sql
    )
        throws Exception
    {
        return TestUtils.count(database.connection(), sql);
    }

    // Saves the given neighbourhoods, each a name and an ID, as one batch.
    private BatchOutcome saveNeighborhoods(
        final Object[]... neighborhoods
    )
        throws Exception
    {
        final InsertBatch.Builder batch = InsertBatch.builder(table("Neighborhood"), NEIGHBORHOOD_COLUMNS);
        for (int i = 0; i < neighborhoods.length; i++) {
            batch.add(
                new Object[]{neighborhoods[i][0], neighborhoods[i][1], "POLYGON EMPTY"},
                "Neighborhood.csv:" + (i + 2)
            );
        }
        return rows.save(batch.build());
    }

    // Inserts a stop whose neighbourhood doesn't exist, with foreign keys switched off.
    private void insertOrphanedStop()
        throws Exception
    {
        try (Statement st = database.connection().createStatement()) {
            st.execute("PRAGMA foreign_keys = OFF");
            st.execute("INSERT INTO BusStop VALUES ('20000', 'Orphan stop', 49.0, -97.0, 'Nowhere')");
            st.execute("PRAGMA foreign_keys = ON");
        }
    }

    // Returns the stop table's foreign key to the neighbourhoods.
    private ForeignKey stopToNeighborhood()
        throws Exception
    {
        return table("BusStop").foreignKeys.getFirst();
    }

    // ---------- saving rows ----------

    @Test
    void savesNewRows()
        throws Exception
    {
        final BatchOutcome outcome = saveNeighborhoods(new Object[]{"Central", 1}, new Object[]{"North", 2});

        assertEquals(2, outcome.inserted());
        assertEquals(0, outcome.alreadyPresent());
        assertTrue(outcome.rejected().isEmpty());
        assertEquals(2, count("SELECT COUNT(*) FROM Neighborhood"));
    }

    @Test
    void countsRowsAlreadyInTheDatabase()
        throws Exception
    {
        saveNeighborhoods(new Object[]{"Central", 1});

        final BatchOutcome outcome = saveNeighborhoods(new Object[]{"Central", 1}, new Object[]{"North", 2});

        assertEquals(1, outcome.inserted());
        assertEquals(1, outcome.alreadyPresent());
        assertEquals(2, count("SELECT COUNT(*) FROM Neighborhood"));
    }

    @Test
    void reportsARefusedRowWithWhereItCameFromAndSavesTheRest()
        throws Exception
    {
        final BatchOutcome outcome = saveNeighborhoods(
            new Object[]{"Central", 1},
            new Object[]{"North", 1},
            new Object[]{"South", 3}
        );

        assertEquals(2, outcome.inserted());
        assertEquals(1, outcome.rejected().size());
        final RejectedRow rejected = outcome.rejected().getFirst();
        assertEquals("Neighborhood.csv:3", rejected.origin());
        assertFalse(rejected.reason().isBlank());
        assertEquals(0, count("SELECT COUNT(*) FROM Neighborhood WHERE Name = 'North'"));
    }

    // ---------- removing orphaned rows ----------

    @Test
    void findsATableWithOrphanedRows()
        throws Exception
    {
        insertOrphanedStop();

        rows.beginForeignKeyCleanup();
        try {
            assertTrue(rows.hasForeignKeyViolations(table("BusStop")));
            assertFalse(rows.hasForeignKeyViolations(table("Neighborhood")));
        } finally {
            rows.rollbackForeignKeyCleanup();
        }
    }

    @Test
    void removesOrphanedRowsAndKeepsTheRemovalOnCommit()
        throws Exception
    {
        insertOrphanedStop();

        rows.beginForeignKeyCleanup();
        final RemovedRows removed = rows.removeOrphans(
            table("BusStop"),
            stopToNeighborhood(),
            table("Neighborhood")
        );
        rows.commitForeignKeyCleanup();

        assertEquals(1, removed.count());
        assertEquals(List.of("20000"), removed.sampleKeys());
        assertEquals(0, count("SELECT COUNT(*) FROM BusStop"));
        assertFalse(rows.hasForeignKeyViolations(table("BusStop")));
    }

    @Test
    void undoesTheRemovalOnRollback()
        throws Exception
    {
        insertOrphanedStop();

        rows.beginForeignKeyCleanup();
        rows.removeOrphans(table("BusStop"), stopToNeighborhood(), table("Neighborhood"));
        rows.rollbackForeignKeyCleanup();

        assertEquals(1, count("SELECT COUNT(*) FROM BusStop"));
    }

    @Test
    void removesNothingFromATableWhoseReferencesHold()
        throws Exception
    {
        saveNeighborhoods(new Object[]{"Central", 1});
        try (Statement st = database.connection().createStatement()) {
            st.execute("INSERT INTO BusStop VALUES ('10001', 'Main', 49.9, -97.1, 'Central')");
        }

        rows.beginForeignKeyCleanup();
        final RemovedRows removed = rows.removeOrphans(
            table("BusStop"),
            stopToNeighborhood(),
            table("Neighborhood")
        );
        rows.commitForeignKeyCleanup();

        assertEquals(0, removed.count());
        assertTrue(removed.sampleKeys().isEmpty());
        assertEquals(1, count("SELECT COUNT(*) FROM BusStop"));
    }

    @Test
    void aBulkLoadCanStartAndFinish()
        throws Exception
    {
        rows.startBulkLoad();
        saveNeighborhoods(new Object[]{"Central", 1});
        rows.finishBulkLoad();

        assertEquals(1, count("SELECT COUNT(*) FROM Neighborhood"));
    }
}
