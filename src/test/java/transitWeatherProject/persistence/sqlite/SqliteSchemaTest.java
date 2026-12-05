package transitWeatherProject.persistence.sqlite;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import transitWeatherProject.logic.domain.TableSchema;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static transitWeatherProject.TestUtils.INSERT_WEATHER;
import static transitWeatherProject.TestUtils.openDatabase;

/**
 * Checks the SQLite schema itself, as the schema store creates it.
 */
class SqliteSchemaTest {

    @TempDir
    Path dir;
    SqliteDatabase database;
    Connection connection;

    @BeforeEach
    void createSchema()
        throws Exception
    {
        database = openDatabase(dir);
        connection = database.connection();
        assertTrue(database.catalogue().tables().isEmpty());
        database.schema().recreateTables();
    }

    @AfterEach
    void close()
        throws Exception
    {
        database.close();
    }

    // Returns the shape of one table.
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

    // ---------- tables and columns ----------

    @Test
    void createsEveryTableAndCanBeReset()
        throws Exception
    {
        database.schema().recreateTables();

        assertEquals(
            List.of(
                "BusRoute", "BusStop", "CategoryLookUp", "Neighborhood", "PassUp",
                "Performance", "StoppedAt", "TimeAndWeather"
            ),
            database.catalogue().tables().stream().map(table -> table.name).sorted().toList()
        );
    }

    @ParameterizedTest(name = "{0}.{1} required: {2}")
    @CsvSource({
        "PassUp, PassUpID, true",
        "PassUp, Time, true",
        "PassUp, RouteNumber, true",
        "PassUp, NeighborhoodName, true",
        "TimeAndWeather, SnowOnGround, true",
        "TimeAndWeather, Category, false"
    })
    void requiresNotNullAndKeyColumnsOnly(
        final String tableName,
        final String column,
        final boolean required
    )
        throws Exception
    {
        assertEquals(required, table(tableName).required.contains(column));
    }

    @Test
    void theInsertSkipsAnExistingCompositeKey()
        throws Exception
    {
        final TableSchema route = table("BusRoute");

        assertEquals(
            "INSERT INTO \"BusRoute\" (\"RouteNumber\", \"RouteDestination\") VALUES (?, ?)"
            + " ON CONFLICT (\"RouteNumber\", \"RouteDestination\") DO NOTHING",
            InsertSql.skippingExistingKeys(route, route.columns)
        );
    }

    @Test
    void theInsertSkipsAnExistingKeyButNotAnotherUniqueValue()
        throws Exception
    {
        assertEquals(
            "INSERT INTO \"Neighborhood\" (\"Name\", \"NeighborhoodID\") VALUES (?, ?)"
            + " ON CONFLICT (\"Name\") DO NOTHING",
            InsertSql.skippingExistingKeys(table("Neighborhood"), List.of("Name", "NeighborhoodID"))
        );
    }

    @Test
    void readsAKeyAndTheTablesItReferences()
        throws Exception
    {
        final TableSchema performance = table("Performance");

        assertEquals(
            List.of(
                "RouteNumber", "RouteDestination", "StopNumber", "Date", "Time",
                "ScheduledTime", "Deviation"
            ),
            performance.primaryKey
        );
        assertEquals(
            Set.of("BusRoute", "BusStop", "StoppedAt", "TimeAndWeather"),
            performance.references
        );
    }

    // ---------- constraints and seed data ----------

    @Test
    void seedsTheCategoryLookUp()
        throws Exception
    {
        try (
            Statement st = connection.createStatement();
            ResultSet rs = st.executeQuery(
                "SELECT Category, StartTime, EndTime FROM CategoryLookUp ORDER BY Category"
            )
        ) {
            assertTrue(rs.next());
            assertEquals(
                "Off-Peak 18:00:00 08:00:00",
                rs.getString(1) + " " + rs.getString(2) + " " + rs.getString(3)
            );
            assertTrue(rs.next());
            assertEquals(
                "Peak 08:00:00 18:00:00",
                rs.getString(1) + " " + rs.getString(2) + " " + rs.getString(3)
            );
            assertFalse(rs.next());
        }
    }

    @ParameterizedTest(name = "NULL key rejected: {0}")
    @CsvSource({
        "CategoryLookUp,'INSERT INTO CategoryLookUp VALUES (NULL, ''01:00:00'', ''02:00:00'')'",
        "Neighborhood,'INSERT INTO Neighborhood VALUES (NULL, 9, ''x'')'",
        "BusStop,'INSERT INTO BusStop VALUES (NULL, ''s'', 49.0, -97.0, NULL)'"
    })
    void rejectsANullSingleColumnPrimaryKey(
        final String table,
        final String insert
    )
        throws Exception
    {
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA foreign_keys = OFF");
            final SQLException e = assertThrows(
                SQLException.class,
                () -> st.execute(insert)
            );
            assertTrue(e.getMessage().contains("NOT NULL constraint failed: " + table), e.getMessage());
        }
    }

    @ParameterizedTest(name = "{0} is {1}")
    @CsvSource({
        "00:00:00,Off-Peak", "07:00:00,Off-Peak", "08:00:00,Peak", "12:00:00,Peak",
        "17:00:00,Peak", "18:00:00,Off-Peak", "23:00:00,Off-Peak"
    })
    void triggerClassifiesEachInsertedHour(
        final String time,
        final String expected
    )
        throws Exception
    {
        try (
            PreparedStatement insert = connection.prepareStatement(
                INSERT_WEATHER + "('2023-09-01', ?, 0.0, 0.0, 0.0, 0.0)"
            )
        ) {
            insert.setString(1, time);
            insert.executeUpdate();
        }

        try (
            PreparedStatement query = connection.prepareStatement(
                "SELECT Category FROM TimeAndWeather WHERE Date = '2023-09-01' AND Time = ?"
            )
        ) {
            query.setString(1, time);
            try (ResultSet rs = query.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(expected, rs.getString(1));
            }
        }
    }
}
