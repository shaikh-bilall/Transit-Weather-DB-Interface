package transitWeatherProject.persistence.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.schema.DependencyOrder;

/** Checks the SQLite schema itself, as the schema store creates it. */
class SqliteSchemaTest {

    @TempDir
    Path dir;
    SqliteDatabase database;
    Connection connection;

    @BeforeEach
    void createSchema() throws Exception {
        database = SqliteDatabase.open(dir.resolve("test.db"));
        connection = database.connection();
        assertTrue(database.catalogue().tables().isEmpty());
        database.schema().recreateTables();
    }

    @AfterEach
    void close() throws Exception {
        database.close();
    }

    private List<TableSchema> tables() throws Exception {
        return database.catalogue().tables();
    }

    @Test
    void createsEveryTableAndCanBeReset() throws Exception {
        database.schema().recreateTables();
        List<String> names = new ArrayList<>();
        for (TableSchema table : tables()) {
            names.add(table.name);
        }
        assertEquals(List.of("BusRoute", "BusStop", "CategoryLookUp", "Neighborhood", "PassUp",
                "Performance", "StoppedAt", "TimeAndWeather"), names.stream().sorted().toList());
    }

    @Test
    void ordersTablesParentsFirst() throws Exception {
        List<TableSchema> tables = DependencyOrder.parentsFirst(tables());
        List<String> seen = new ArrayList<>();
        for (TableSchema table : tables) {
            for (String parent : table.references) {
                assertTrue(seen.contains(parent), table.name + " is ordered before its parent " + parent);
            }
            seen.add(table.name);
        }
    }

    @Test
    void requiresNotNullAndKeyColumnsOnly() throws Exception {
        TableSchema passUp = tables().stream()
                .filter(t -> t.name.equals("PassUp")).findFirst().orElseThrow();
        assertTrue(passUp.required.contains("PassUpID"));
        assertTrue(passUp.required.contains("Time"));
        assertFalse(passUp.required.contains("RouteNumber"));
        assertFalse(passUp.required.contains("NeighborhoodName"));
        TableSchema weather = tables().stream()
                .filter(t -> t.name.equals("TimeAndWeather")).findFirst().orElseThrow();
        assertFalse(weather.required.contains("Category"), "Category is filled by the database");
    }

    @Test
    void seedsTheCategoryLookUp() throws Exception {
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT Category, StartTime, EndTime FROM CategoryLookUp ORDER BY Category")) {
            assertTrue(rs.next());
            assertEquals("Off-Peak 18:00:00 08:00:00", rs.getString(1) + " " + rs.getString(2) + " " + rs.getString(3));
            assertTrue(rs.next());
            assertEquals("Peak 08:00:00 18:00:00", rs.getString(1) + " " + rs.getString(2) + " " + rs.getString(3));
            assertFalse(rs.next());
        }
    }

    @ParameterizedTest
    @CsvSource({"CategoryLookUp,'INSERT INTO CategoryLookUp VALUES (NULL, ''01:00:00'', ''02:00:00'')'",
            "Neighborhood,'INSERT INTO Neighborhood VALUES (NULL, 9, ''x'')'",
            "BusStop,'INSERT INTO BusStop VALUES (NULL, ''s'', 49.0, -97.0, NULL)'"})
    void rejectsANullSingleColumnPrimaryKey(String table, String insert) throws Exception {
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA foreign_keys = OFF");
            SQLException e = assertThrows(SQLException.class, () -> st.execute(insert));
            assertTrue(e.getMessage().contains("NOT NULL constraint failed: " + table), e.getMessage());
        }
    }

    @ParameterizedTest
    @CsvSource({"00:00:00,Off-Peak", "07:00:00,Off-Peak", "08:00:00,Peak", "12:00:00,Peak",
            "17:00:00,Peak", "18:00:00,Off-Peak", "23:00:00,Off-Peak"})
    void triggerClassifiesEachInsertedHour(String time, String expected) throws Exception {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO TimeAndWeather (Date, Time) VALUES ('2023-09-01', ?)")) {
            insert.setString(1, time);
            insert.executeUpdate();
        }
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT Category FROM TimeAndWeather WHERE Date = '2023-09-01' AND Time = ?")) {
            query.setString(1, time);
            try (ResultSet rs = query.executeQuery()) {
                assertTrue(rs.next());
                assertEquals(expected, rs.getString(1));
            }
        }
    }

    @Test
    void theInsertTargetsThePrimaryKey() throws Exception {
        Map<String, TableSchema> byName = new HashMap<>();
        for (TableSchema t : tables()) {
            byName.put(t.name, t);
        }
        TableSchema route = byName.get("BusRoute");
        assertEquals("INSERT INTO \"BusRoute\" (\"RouteNumber\", \"RouteDestination\") VALUES (?, ?)"
                        + " ON CONFLICT (\"RouteNumber\", \"RouteDestination\") DO NOTHING",
                InsertSql.skippingExistingKeys(route, route.columns));
        TableSchema hood = byName.get("Neighborhood");
        assertEquals("INSERT INTO \"Neighborhood\" (\"Name\", \"NeighborhoodID\") VALUES (?, ?)"
                        + " ON CONFLICT (\"Name\") DO NOTHING",
                InsertSql.skippingExistingKeys(hood, List.of("Name", "NeighborhoodID")));
        assertEquals(List.of("RouteNumber", "RouteDestination", "StopNumber", "Date", "Time",
                "ScheduledTime", "Deviation"), byName.get("Performance").primaryKey);
        assertEquals(Set.of("BusRoute", "BusStop", "StoppedAt", "TimeAndWeather"),
                byName.get("Performance").references);
    }
}
