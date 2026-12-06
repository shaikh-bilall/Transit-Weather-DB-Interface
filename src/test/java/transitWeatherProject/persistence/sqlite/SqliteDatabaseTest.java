package transitWeatherProject.persistence.sqlite;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import transitWeatherProject.TestUtils;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Opens and closes SQLite database files, and builds their tables, indexes and statistics.
 */
class SqliteDatabaseTest {

    private static final int TABLES = 8;

    @TempDir
    Path dir;

    // Returns the number of indexes the database's user created.
    private static long indexCount(
        final Connection connection
    )
        throws Exception
    {
        return TestUtils.count(
            connection,
            "SELECT COUNT(*) FROM sqlite_master WHERE type = 'index' AND sql IS NOT NULL"
        );
    }

    // ---------- opening and closing ----------

    @Test
    void aDatabaseFileKeepsItsTablesBetweenSessions()
        throws Exception
    {
        final Path file = dir.resolve("kept.db");
        try (SqliteDatabase database = SqliteDatabase.open(file)) {
            database.schema().recreateTables();
        }

        try (SqliteDatabase database = SqliteDatabase.open(file)) {
            assertEquals(TABLES, database.catalogue().tables().size());
        }
    }

    @Test
    void closingTheDatabaseClosesTheSession()
        throws Exception
    {
        final SqliteDatabase database = SqliteDatabase.open(dir.resolve("closed.db"));
        final Connection connection = database.connection();

        database.close();

        assertTrue(connection.isClosed());
    }

    @Test
    void aConnectionEnforcesForeignKeys()
        throws Exception
    {
        try (Connection connection = SqliteConnections.openWithForeignKeys(dir.resolve("keys.db"))) {
            assertEquals(1, TestUtils.count(connection, "PRAGMA foreign_keys"));
        }
    }

    // ---------- tables, indexes and statistics ----------

    @Test
    void recreatingTheTablesEmptiesThem()
        throws Exception
    {
        try (SqliteDatabase database = SqliteDatabase.open(dir.resolve("reset.db"))) {
            database.schema().recreateTables();
            try (Statement st = database.connection().createStatement()) {
                st.execute("INSERT INTO BusRoute VALUES ('11', 'Downtown')");
            }

            database.schema().recreateTables();

            assertEquals(0, TestUtils.count(database.connection(), "SELECT COUNT(*) FROM BusRoute"));
        }
    }

    @Test
    void createsTheIndexes()
        throws Exception
    {
        try (SqliteDatabase database = SqliteDatabase.open(dir.resolve("indexes.db"))) {
            database.schema().recreateTables();
            final long before = indexCount(database.connection());

            database.schema().createIndexes();

            assertTrue(indexCount(database.connection()) > before);
        }
    }

    @Test
    void updatesTheStatistics()
        throws Exception
    {
        try (SqliteDatabase database = SqliteDatabase.open(dir.resolve("stats.db"))) {
            database.schema().recreateTables();
            database.schema().createIndexes();

            database.schema().updateStatistics();

            assertEquals(
                1,
                TestUtils.count(
                    database.connection(),
                    "SELECT COUNT(*) FROM sqlite_master WHERE name = 'sqlite_stat1'"
                )
            );
        }
    }
}
