package transitWeatherProject.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import transitWeatherProject.database.SchemaManager;
import transitWeatherProject.database.SqliteConnections;
import transitWeatherProject.datafiles.TableFiles;
import transitWeatherProject.loader.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.loader.exceptions.UnknownCsvColumnException;
import transitWeatherProject.schema.exceptions.ForeignKeyToMissingTableException;
import transitWeatherProject.schema.SchemaReader;
import transitWeatherProject.schema.TableSchema;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Loads small, schema-shaped data/db/ fixtures into a fresh SQLite file. */
class DatabaseLoaderTest {

    @TempDir
    Path dataDir;
    Path db;
    Connection connection;

    @BeforeEach
    void setUp() throws Exception {
        db = Files.createDirectory(dataDir.resolve("db"));
        connection = SqliteConnections.openWithForeignKeys(dataDir.resolve("test.db"));
        SchemaManager.recreateTables(connection);
        writeValidFixture();
    }

    @AfterEach
    void tearDown() throws Exception {
        connection.close();
    }

    private void file(String name, String... lines) throws IOException {
        Files.writeString(db.resolve(name), String.join("\n", lines) + "\n", StandardCharsets.UTF_8);
    }

    private void writeValidFixture() throws IOException {
        file("TimeAndWeather-2023-09.csv",
                "Date,Time,Temperature,SnowOnGround,WindChill,Precipitation",
                "2023-09-01,07:00:00,10.5,,,0.0",
                "2023-09-01,08:00:00,11.0,0.0,-2.0,1.5");
        file("Neighborhood.csv",
                "Name,NeighborhoodID,Polygon",
                "Central,1,\"POLYGON ((0 0, 1 0, 1 1, 0 0))\"");
        file("BusStop.csv",
                "StopNumber,StopName,Latitude,Longitude,NeighborhoodName",
                "00100,\"Main, at Broadway\",49.9,-97.1,Central",
                "10001,Osborne at Mulvey,49.87,-97.14,Central");
        file("BusRoute.csv",
                "RouteNumber,RouteDestination",
                "BLUE,Downtown");
        file("StoppedAt.csv",
                "RouteNumber,RouteDestination,StopNumber",
                "BLUE,Downtown,00100",
                "BLUE,Downtown,10001");
        file("Performance-2023-09.csv",
                "RouteNumber,RouteDestination,StopNumber,Date,Time,ScheduledTime,Deviation",
                "BLUE,Downtown,00100,2023-09-01,07:00:00,07:31:20,58",
                "BLUE,Downtown,00100,2023-09-01,07:00:00,07:31:20,-5",   // same slot, distinct observation
                "BLUE,Downtown,10001,2023-09-01,08:00:00,08:02:00,0");
        file("PassUp-2023-09.csv",
                "PassUpID,PassUpType,Date,PassUpTime,Time,Longitude,Latitude,RouteNumber,RouteDestination,NeighborhoodName",
                "1,Full Bus Pass-Up,2023-09-01,08:15:00,08:00:00,-97.1,49.9,BLUE,Downtown,Central",
                "2,Wheelchair User Pass-Up,2023-09-01,07:59:59,07:00:00,-97.2,49.8,,,");
    }

    private DatabaseLoader load(int batchSize) throws Exception {
        DatabaseLoader loader = new DatabaseLoader(connection, batchSize,
                new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8));
        loader.load(new TableFiles(dataDir));
        return loader;
    }

    private long count(String sql) throws Exception {
        try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private String text(String sql) throws Exception {
        try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            return rs.next() ? rs.getString(1) : null;
        }
    }

    @Test
    void loadsEveryTableWithoutRejectionsOrForeignKeyViolations() throws Exception {
        Map<String, TableStats> stats = load(50_000).stats();

        assertEquals(2, count("SELECT COUNT(*) FROM TimeAndWeather"));
        assertEquals(1, count("SELECT COUNT(*) FROM Neighborhood"));
        assertEquals(2, count("SELECT COUNT(*) FROM BusStop"));
        assertEquals(1, count("SELECT COUNT(*) FROM BusRoute"));
        assertEquals(2, count("SELECT COUNT(*) FROM StoppedAt"));
        assertEquals(3, count("SELECT COUNT(*) FROM Performance"));
        assertEquals(2, count("SELECT COUNT(*) FROM PassUp"));
        for (TableStats ts : stats.values()) {
            assertEquals(0, ts.rejected().total(), ts.table + " rejected rows: " + ts.rejected().byReason());
        }
        assertEquals(0, count("SELECT COUNT(*) FROM pragma_foreign_key_check"));
    }

    @Test
    void storesValuesWithTheSchemasTypesAndNulls() throws Exception {
        load(50_000);
        assertEquals("text", text("SELECT typeof(StopNumber) FROM BusStop WHERE StopName LIKE 'Main%'"));
        assertEquals("00100", text("SELECT StopNumber FROM BusStop WHERE StopName LIKE 'Main%'"));
        assertEquals("Main, at Broadway", text("SELECT StopName FROM BusStop WHERE StopNumber = '00100'"));
        assertEquals("integer", text("SELECT typeof(Deviation) FROM Performance LIMIT 1"));
        assertEquals("real", text("SELECT typeof(Temperature) FROM TimeAndWeather LIMIT 1"));
        assertEquals("null", text("SELECT typeof(SnowOnGround) FROM TimeAndWeather WHERE Time = '07:00:00'"));
        assertNull(text("SELECT RouteNumber FROM PassUp WHERE PassUpID = 2"));
        assertNull(text("SELECT NeighborhoodName FROM PassUp WHERE PassUpID = 2"));
    }

    @Test
    void theDatabaseClassifiesHoursIntoCategories() throws Exception {
        load(50_000);
        assertEquals("Off-Peak", text("SELECT Category FROM TimeAndWeather WHERE Time = '07:00:00'"));
        assertEquals("Peak", text("SELECT Category FROM TimeAndWeather WHERE Time = '08:00:00'"));
    }

    @Test
    void reloadingTheSameFilesInsertsNothing() throws Exception {
        load(50_000);
        Map<String, TableStats> second = load(50_000).stats();
        for (TableStats ts : second.values()) {
            assertEquals(0, ts.inserted, ts.table);
            assertEquals(ts.rowsRead, ts.skippedExisting, ts.table);
        }
        assertEquals(3, count("SELECT COUNT(*) FROM Performance"));
    }

    @Test
    void addsANewMonthToAnExistingDatabase() throws Exception {
        load(50_000);
        file("TimeAndWeather-2023-10.csv",
                "Date,Time,Temperature,SnowOnGround,WindChill,Precipitation",
                "2023-10-02,09:00:00,5.0,,,0.0");
        file("Performance-2023-10.csv",
                "RouteNumber,RouteDestination,StopNumber,Date,Time,ScheduledTime,Deviation",
                "BLUE,Downtown,10001,2023-10-02,09:00:00,09:10:00,-30");

        TableStats performance = load(50_000).stats().get("Performance");
        assertEquals(1, performance.inserted);
        assertEquals(3, performance.skippedExisting);
        assertEquals(4, count("SELECT COUNT(*) FROM Performance"));
        assertEquals("Peak", text("SELECT Category FROM TimeAndWeather WHERE Date = '2023-10-02'"));
    }

    @Test
    void rejectsOnlyTheRowsThatBreakAConstraint() throws Exception {
        file("Performance-2023-09.csv",
                "RouteNumber,RouteDestination,StopNumber,Date,Time,ScheduledTime,Deviation",
                "BLUE,Downtown,00100,2023-09-01,07:00:00,07:31:20,58",
                "BLUE,Downtown,99999,2023-09-01,07:00:00,07:40:00,10",    // stop doesn't exist
                "BLUE,Downtown,00100,2023-09-01,07:00:00,07:45:00,",      // Deviation is a key column
                "BLUE,Downtown,10001,2023-09-01,08:00:00,08:02:00,0",
                "BLUE,Downtown,10001,2023-09-02,08:00:00,08:02:00,0");    // hour not in TimeAndWeather
        file("PassUp-2023-09.csv",
                "PassUpID,PassUpType,Date,PassUpTime,Time,Longitude,Latitude,RouteNumber,RouteDestination,NeighborhoodName",
                "1,Full Bus Pass-Up,2023-09-01,08:15:00,08:00:00,-97.1,49.9,BLUE,,Central");  // route without destination

        // Batch size 2 spreads the bad rows over several batches, including a failing first batch.
        Map<String, TableStats> stats = load(2).stats();

        TableStats performance = stats.get("Performance");
        assertEquals(2, performance.inserted);
        assertEquals(3, performance.rejected().total());
        assertEquals(2L, performance.rejected().byReason().get("FOREIGN KEY constraint failed"));
        assertEquals(1L, performance.rejected().byReason().get("NULL primary key: Performance.Deviation"));
        assertEquals("Performance-2023-09.csv:3",
                performance.rejected().samples("FOREIGN KEY constraint failed").get(0));

        TableStats passUp = stats.get("PassUp");
        assertEquals(0, passUp.inserted);
        assertEquals(1, passUp.rejected().total());
        assertTrue(passUp.rejected().byReason().keySet().iterator().next().startsWith("CHECK constraint failed"),
                passUp.rejected().byReason().toString());

        assertEquals(0, count("SELECT COUNT(*) FROM pragma_foreign_key_check"));
    }

    @Test
    void aRowWithAnExistingPrimaryKeyIsSkippedAndTheOldRowKept() throws Exception {
        load(50_000);
        file("TimeAndWeather-2023-09.csv",
                "Date,Time,Temperature,SnowOnGround,WindChill,Precipitation",
                "2023-09-01,07:00:00,-3.0,2.0,,0.0",     // different values
                "2023-09-01,08:00:00,11.0,0.0,-2.0,1.5"); // same values
        file("BusStop.csv",
                "StopNumber,StopName,Latitude,Longitude,NeighborhoodName",
                "00100,Main at Broadway (renamed),49.9,-97.1,Central",
                "10001,Osborne at Mulvey,49.87,-97.14,Central");

        Map<String, TableStats> stats = load(50_000).stats();

        TableStats weather = stats.get("TimeAndWeather");
        assertEquals(0, weather.inserted);
        assertEquals(2, weather.skippedExisting);
        assertEquals("10.5", text("SELECT Temperature FROM TimeAndWeather WHERE Time = '07:00:00'"));
        assertNull(text("SELECT SnowOnGround FROM TimeAndWeather WHERE Time = '07:00:00'"));
        assertEquals(2, count("SELECT COUNT(*) FROM TimeAndWeather"));

        TableStats stops = stats.get("BusStop");
        assertEquals(2, stops.skippedExisting);
        assertEquals("Main, at Broadway", text("SELECT StopName FROM BusStop WHERE StopNumber = '00100'"));
    }

    @Test
    void aRepeatedKeyWithinTheFilesKeepsTheFirstRow() throws Exception {
        file("BusStop.csv",
                "StopNumber,StopName,Latitude,Longitude,NeighborhoodName",
                "00100,First,49.9,-97.1,Central",
                "10001,Osborne at Mulvey,49.87,-97.14,Central",
                "00100,Last,49.9,-97.1,Central");
        TableStats stops = load(2).stats().get("BusStop");
        assertEquals(2, stops.inserted);
        assertEquals(1, stops.skippedExisting);
        assertEquals("First", text("SELECT StopName FROM BusStop WHERE StopNumber = '00100'"));
    }

    @Test
    void duplicatesAreMatchedOnThePrimaryKeyOnly() throws Exception {
        // A new Name (the key) with an existing NeighborhoodID breaks UNIQUE: rejected, not skipped.
        file("Neighborhood.csv",
                "Name,NeighborhoodID,Polygon",
                "Central,1,\"POLYGON ((0 0, 1 0, 1 1, 0 0))\"",
                "Downtown,1,\"POLYGON ((0 0, 2 0, 2 2, 0 0))\"");
        TableStats neighborhoods = load(50_000).stats().get("Neighborhood");
        assertEquals(1, neighborhoods.inserted);
        assertEquals(0, neighborhoods.skippedExisting);
        assertEquals(1L, neighborhoods.rejected().byReason().get("UNIQUE constraint failed: Neighborhood.NeighborhoodID"));
        assertEquals(0, count("SELECT COUNT(*) FROM Neighborhood WHERE Name = 'Downtown'"));
    }

    @Test
    void anExistingKeyIsSkippedEvenWhenItsOtherValuesBreakAForeignKey() throws Exception {
        load(50_000);
        file("PassUp-2023-09.csv",
                "PassUpID,PassUpType,Date,PassUpTime,Time,Longitude,Latitude,RouteNumber,RouteDestination,NeighborhoodName",
                "1,Full Bus Pass-Up,2023-09-01,08:15:00,08:00:00,-97.1,49.9,BLUE,Nowhere,Central");
        TableStats passUp = load(50_000).stats().get("PassUp");
        assertEquals(1, passUp.skippedExisting);
        assertEquals(0, passUp.rejected().total());
        assertEquals("Downtown", text("SELECT RouteDestination FROM PassUp WHERE PassUpID = 1"));
    }

    @Test
    void rowsWithANullPrimaryKeyAreRejected() throws Exception {
        file("BusStop.csv",
                "StopNumber,StopName,Latitude,Longitude,NeighborhoodName",
                "00100,\"Main, at Broadway\",49.9,-97.1,Central",
                "10001,Osborne at Mulvey,49.87,-97.14,Central",
                ",No number,49.0,-97.0,Central");
        file("PassUp-2023-09.csv",
                "PassUpID,PassUpType,Date,PassUpTime,Time,Longitude,Latitude,RouteNumber,RouteDestination,NeighborhoodName",
                ",Full Bus Pass-Up,2023-09-01,08:15:00,08:00:00,-97.1,49.9,BLUE,Downtown,Central");
        Map<String, TableStats> stats = load(50_000).stats();
        assertEquals(1L, stats.get("BusStop").rejected().byReason().get("NULL primary key: BusStop.StopNumber"));
        assertEquals(1L, stats.get("PassUp").rejected().byReason().get("NULL primary key: PassUp.PassUpID"));
        assertEquals(2, count("SELECT COUNT(*) FROM BusStop"));
        assertEquals(0, count("SELECT COUNT(*) FROM PassUp"));   // no rowid was invented for it
    }

    @Test
    void theKeyCheckRemovesViolationsAlreadyInTheDatabaseAndTheirChildren() throws Exception {
        load(50_000);
        // Rows that only get in with foreign keys off (e.g. an older or manual load).
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA foreign_keys = OFF");
            st.execute("INSERT INTO Neighborhood (Name, NeighborhoodID, Polygon) VALUES (NULL, 9, 'x')");
            st.execute("INSERT INTO BusStop VALUES ('20000', 'Orphan stop', 49.0, -97.0, 'Nowhere')");
            st.execute("INSERT INTO StoppedAt VALUES ('BLUE', 'Downtown', '20000')");
            st.execute("INSERT INTO Performance VALUES ('BLUE', 'Downtown', '20000', '2023-09-01',"
                    + " '07:00:00', '07:10:00', 5)");
            st.execute("INSERT INTO PassUp (PassUpID, PassUpType, Date, PassUpTime, Time, Longitude, Latitude)"
                    + " VALUES (50, 'Full Bus Pass-Up', '2024-01-01', '08:15:00', '08:00:00', -97.1, 49.9)");
            st.execute("PRAGMA foreign_keys = ON");
        }

        Map<String, TableStats> stats = load(50_000).stats();

        assertEquals(1L, stats.get("Neighborhood").removed().byReason().get("NULL primary key: Neighborhood.Name"));
        assertEquals(1L, stats.get("BusStop").removed().byReason()
                .get("FOREIGN KEY BusStop[NeighborhoodName] -> Neighborhood"));
        assertEquals(List.of("20000"), stats.get("BusStop")
                .removed().samples("FOREIGN KEY BusStop[NeighborhoodName] -> Neighborhood"));
        assertEquals(1L, stats.get("StoppedAt").removed().byReason().get("FOREIGN KEY StoppedAt[StopNumber] -> BusStop"));
        assertEquals(1, stats.get("Performance").removed().total());
        assertEquals(1L, stats.get("PassUp").removed().byReason()
                .get("FOREIGN KEY PassUp[Date, Time] -> TimeAndWeather"));

        assertEquals(0, count("SELECT COUNT(*) FROM pragma_foreign_key_check"));
        assertEquals(0, count("SELECT COUNT(*) FROM Neighborhood WHERE Name IS NULL"));
        assertEquals(3, count("SELECT COUNT(*) FROM Performance"));
        assertEquals(2, count("SELECT COUNT(*) FROM PassUp"));
        assertEquals(1, count("PRAGMA foreign_keys"), "foreign keys are switched back on");
    }

    @Test
    void theInsertTargetsThePrimaryKey() throws Exception {
        Map<String, TableSchema> tables = new java.util.HashMap<>();
        for (TableSchema t : SchemaReader.readParentsFirst(connection)) {
            tables.put(t.name, t);
        }
        TableSchema route = tables.get("BusRoute");
        assertEquals("INSERT INTO \"BusRoute\" (\"RouteNumber\", \"RouteDestination\") VALUES (?, ?)"
                        + " ON CONFLICT (\"RouteNumber\", \"RouteDestination\") DO NOTHING",
                InsertSql.skippingExistingKeys(route, route.columns));
        TableSchema hood = tables.get("Neighborhood");
        assertEquals("INSERT INTO \"Neighborhood\" (\"Name\", \"NeighborhoodID\") VALUES (?, ?)"
                        + " ON CONFLICT (\"Name\") DO NOTHING",
                InsertSql.skippingExistingKeys(hood, List.of("Name", "NeighborhoodID")));
        assertEquals(List.of("Name"), hood.nullableKey);
        assertEquals(List.of(), tables.get("PassUp").nullableKey, "an INTEGER PRIMARY KEY is never NULL");
        assertEquals(List.of("RouteNumber", "RouteDestination", "StopNumber", "Date", "Time",
                "ScheduledTime", "Deviation"), tables.get("Performance").primaryKey);
        assertEquals("BusRoute", tables.get("Performance").foreignKeys.get(0).parent());
    }

    @Test
    void rejectsAFileWithAnUnknownColumn() throws Exception {
        file("BusRoute.csv",
                "RouteNumber,RouteDestination,Colour",
                "BLUE,Downtown,blue");
        assertThrows(UnknownCsvColumnException.class, () -> load(50_000));
        assertEquals(0, count("SELECT COUNT(*) FROM BusRoute"));
    }

    @Test
    void rejectsAFileMissingARequiredColumn() throws Exception {
        file("BusRoute.csv",
                "RouteNumber",
                "BLUE");
        assertThrows(MissingRequiredCsvColumnException.class, () -> load(50_000));
    }

    @Test
    void acceptsColumnsInAnyOrderAndOmittedNullableColumns() throws Exception {
        file("TimeAndWeather-2023-09.csv",
                "Temperature,Time,Date",
                "10.5,07:00:00,2023-09-01",
                "11.0,08:00:00,2023-09-01");
        load(50_000);
        assertEquals("10.5", text("SELECT Temperature FROM TimeAndWeather WHERE Time = '07:00:00'"));
        assertNull(text("SELECT Precipitation FROM TimeAndWeather WHERE Time = '07:00:00'"));
    }

    @Test
    void skipsTablesThatHaveNoFiles() throws Exception {
        for (String name : new String[] {"PassUp-2023-09.csv", "Performance-2023-09.csv"}) {
            Files.delete(db.resolve(name));
        }
        Map<String, TableStats> stats = load(50_000).stats();
        assertEquals(0, stats.get("Performance").filesRead);
        assertEquals(0, count("SELECT COUNT(*) FROM Performance"));
        assertEquals(2, count("SELECT COUNT(*) FROM StoppedAt"));
        assertFalse(stats.get("CategoryLookUp").filesRead > 0);
    }

    @Test
    void requiresTheSchemaToExist(@TempDir Path other) throws Exception {
        try (Connection empty = SqliteConnections.openWithForeignKeys(other.resolve("empty.db"))) {
            DatabaseLoader loader = new DatabaseLoader(empty, 10, new PrintStream(new ByteArrayOutputStream()));
            assertThrows(IllegalStateException.class, () -> loader.load(new TableFiles(dataDir)));
        }
    }

    @Test
    void rejectsAForeignKeyToATableTheDatabaseDoesNotHave() throws Exception {
        try (Statement st = connection.createStatement()) {
            st.execute("CREATE TABLE Orphan (Id INTEGER PRIMARY KEY, Missing TEXT REFERENCES NoSuchTable (Name))");
        }
        assertThrows(ForeignKeyToMissingTableException.class, () -> load(50_000));
    }
}
