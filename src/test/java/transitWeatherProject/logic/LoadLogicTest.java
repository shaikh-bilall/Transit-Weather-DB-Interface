package transitWeatherProject.logic;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import transitWeatherProject.TestUtils;
import transitWeatherProject.logic.domain.ForeignKeyCleanupStep;
import transitWeatherProject.logic.domain.IndexStep;
import transitWeatherProject.logic.domain.Load;
import transitWeatherProject.logic.domain.LoadStep;
import transitWeatherProject.logic.domain.LoadTableStep;
import transitWeatherProject.logic.domain.TableStats;
import transitWeatherProject.logic.exceptions.ForeignKeyToMissingTableException;
import transitWeatherProject.logic.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.logic.exceptions.TableWithoutPrimaryKeyException;
import transitWeatherProject.logic.exceptions.UnknownCsvColumnException;
import transitWeatherProject.logic.load.datafiles.exceptions.MissingDbDirectoryException;
import transitWeatherProject.persistence.Persistence;
import transitWeatherProject.persistence.sqlite.SqliteDatabase;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static transitWeatherProject.TestUtils.openDatabaseWithTables;

/**
 * Loads small, schema-shaped data/db/ fixtures into a fresh SQLite file.
 */
class LoadLogicTest {

    // Large enough that every fixture file is saved in one batch.
    private static final int ONE_BATCH = 50_000;
    // Small enough that the bad rows of a fixture fall into several batches, including the first.
    private static final int SMALL_BATCH = 2;
    private static final int TABLES = 8;

    private static final String WEATHER_HEADER = "Date,Time,Temperature,SnowOnGround,WindChill,Precipitation";
    private static final String BUS_STOP_HEADER = "StopNumber,StopName,Latitude,Longitude,NeighborhoodName";
    private static final String PERFORMANCE_HEADER =
        "RouteNumber,RouteDestination,StopNumber,Date,Time,ScheduledTime,Deviation";
    private static final String PASS_UP_HEADER =
        "PassUpID,PassUpType,Date,PassUpTime,Time,Longitude,Latitude,"
        + "RouteNumber,RouteDestination,NeighborhoodName";

    private static final String FOREIGN_KEY_FAILED = "FOREIGN KEY constraint failed";

    @TempDir
    Path dataDir;
    Path db;
    SqliteDatabase database;
    Connection connection;

    @BeforeEach
    void setUp()
        throws Exception
    {
        db = Files.createDirectory(dataDir.resolve("db"));
        database = openDatabaseWithTables(dataDir);
        connection = database.connection();
        writeValidFixture();
    }

    @AfterEach
    void tearDown()
        throws Exception
    {
        database.close();
    }

    // Writes a CSV file with the given lines to the db folder.
    private void file(
        final String name,
        final String... lines
    )
        throws IOException
    {
        Files.writeString(db.resolve(name), String.join("\n", lines) + "\n", StandardCharsets.UTF_8);
    }

    // Writes one valid file for every table.
    private void writeValidFixture()
        throws IOException
    {
        file(
            "TimeAndWeather-2023-09.csv",
            WEATHER_HEADER,
            "2023-09-01,07:00:00,10.5,0.0,10.5,0.0",
            "2023-09-01,08:00:00,11.0,0.0,-2.0,1.5"
        );
        file(
            "Neighborhood.csv",
            "Name,NeighborhoodID,Polygon",
            "Central,1,\"POLYGON ((0 0, 1 0, 1 1, 0 0))\""
        );
        file(
            "BusStop.csv",
            BUS_STOP_HEADER,
            "00100,\"Main, at Broadway\",49.9,-97.1,Central",
            "10001,Osborne at Mulvey,49.87,-97.14,Central"
        );
        file(
            "BusRoute.csv",
            "RouteNumber,RouteDestination",
            "BLUE,Downtown"
        );
        file(
            "StoppedAt.csv",
            "RouteNumber,RouteDestination,StopNumber",
            "BLUE,Downtown,00100",
            "BLUE,Downtown,10001"
        );
        file(
            "Performance-2023-09.csv",
            PERFORMANCE_HEADER,
            "BLUE,Downtown,00100,2023-09-01,07:00:00,07:31:20,58",
            "BLUE,Downtown,00100,2023-09-01,07:00:00,07:31:20,-5",   // same slot, distinct observation
            "BLUE,Downtown,10001,2023-09-01,08:00:00,08:02:00,0"
        );
        file(
            "PassUp-2023-09.csv",
            PASS_UP_HEADER,
            "1,Full Bus Pass-Up,2023-09-01,08:15:00,08:00:00,-97.1,49.9,BLUE,Downtown,Central",
            "2,Wheelchair User Pass-Up,2023-09-01,07:59:59,07:00:00,-97.2,49.8,BLUE,Downtown,Central"
        );
    }

    // Runs a whole load and returns each table's counts by table name.
    private Map<String, TableStats> load(
        final int batchSize
    )
        throws Exception
    {
        final LoadLogic loads = new TransitWeatherLoadLogic(dataDir, batchSize);
        loads.checkDataFolder();

        Load load = loads.planLoad();
        while (!load.finished()) {
            load = loads.runNextStep(load);
        }

        final Map<String, TableStats> stats = new LinkedHashMap<>();
        for (TableStats tableStats : load.report().tables()) {
            stats.put(tableStats.table, tableStats);
        }
        return stats;
    }

    // Returns the number a query counts.
    private long count(
        final String sql
    )
        throws Exception
    {
        return TestUtils.count(connection, sql);
    }

    // Returns the first value a query returns, if it returns any.
    private String text(
        final String sql
    )
        throws Exception
    {
        return TestUtils.text(connection, sql);
    }

    // ---------- a valid load ----------

    @ParameterizedTest(name = "loads {0}")
    @CsvSource({
        "TimeAndWeather, 2",
        "Neighborhood, 1",
        "BusStop, 2",
        "BusRoute, 1",
        "StoppedAt, 2",
        "Performance, 3",
        "PassUp, 2"
    })
    void loadsEveryRowOfATable(
        final String table,
        final long expectedRows
    )
        throws Exception
    {
        load(ONE_BATCH);

        assertEquals(expectedRows, count("SELECT COUNT(*) FROM " + table));
    }

    @Test
    void aValidLoadRejectsNothingAndBreaksNoForeignKey()
        throws Exception
    {
        final Map<String, TableStats> stats = load(ONE_BATCH);

        for (TableStats tableStats : stats.values()) {
            assertEquals(
                0,
                tableStats.rejected().total(),
                tableStats.table + " rejected rows: " + tableStats.rejected().byReason()
            );
        }
        assertEquals(0, count("SELECT COUNT(*) FROM pragma_foreign_key_check"));
    }

    // name, query, expected value
    static Stream<Arguments> storedValues() {
        return Stream.of(
            Arguments.of("stop number is text",
                "SELECT typeof(StopNumber) FROM BusStop WHERE StopName LIKE 'Main%'", "text"),
            Arguments.of("stop number keeps its leading zeros",
                "SELECT StopNumber FROM BusStop WHERE StopName LIKE 'Main%'", "00100"),
            Arguments.of("a quoted field keeps its comma",
                "SELECT StopName FROM BusStop WHERE StopNumber = '00100'", "Main, at Broadway"),
            Arguments.of("deviation is an integer",
                "SELECT typeof(Deviation) FROM Performance LIMIT 1", "integer"),
            Arguments.of("temperature is real",
                "SELECT typeof(Temperature) FROM TimeAndWeather LIMIT 1", "real"),
            Arguments.of("a whole-number snow depth is real",
                "SELECT typeof(SnowOnGround) FROM TimeAndWeather WHERE Time = '07:00:00'", "real"),
            Arguments.of("a pass-up keeps its destination",
                "SELECT RouteDestination FROM PassUp WHERE PassUpID = 2", "Downtown")
        );
    }

    @ParameterizedTest(name = "stores: {0}")
    @MethodSource("storedValues")
    void storesValuesWithTheSchemasTypes(
        final String name,
        final String sql,
        final String expected
    )
        throws Exception
    {
        load(ONE_BATCH);

        assertEquals(expected, text(sql));
    }

    @ParameterizedTest(name = "{0} is {1}")
    @CsvSource({
        "07:00:00, Off-Peak",
        "08:00:00, Peak"
    })
    void theDatabaseClassifiesHoursIntoCategories(
        final String time,
        final String category
    )
        throws Exception
    {
        load(ONE_BATCH);

        assertEquals(category, text("SELECT Category FROM TimeAndWeather WHERE Time = '" + time + "'"));
    }

    // ---------- loading into a populated database ----------

    @Test
    void reloadingTheSameFilesInsertsNothing()
        throws Exception
    {
        load(ONE_BATCH);
        final Map<String, TableStats> second = load(ONE_BATCH);

        for (TableStats tableStats : second.values()) {
            assertEquals(0, tableStats.inserted, tableStats.table);
            assertEquals(tableStats.rowsRead, tableStats.skippedExisting, tableStats.table);
        }
        assertEquals(3, count("SELECT COUNT(*) FROM Performance"));
    }

    @Test
    void addsANewMonthToAnExistingDatabase()
        throws Exception
    {
        load(ONE_BATCH);
        file(
            "TimeAndWeather-2023-10.csv",
            WEATHER_HEADER,
            "2023-10-02,09:00:00,5.0,0.0,5.0,0.0"
        );
        file(
            "Performance-2023-10.csv",
            PERFORMANCE_HEADER,
            "BLUE,Downtown,10001,2023-10-02,09:00:00,09:10:00,-30"
        );

        final TableStats performance = load(ONE_BATCH).get("Performance");

        assertEquals(1, performance.inserted);
        assertEquals(3, performance.skippedExisting);
        assertEquals(4, count("SELECT COUNT(*) FROM Performance"));
        assertEquals("Peak", text("SELECT Category FROM TimeAndWeather WHERE Date = '2023-10-02'"));
    }

    @Test
    void aRowWithAnExistingPrimaryKeyIsSkippedAndTheOldRowKept()
        throws Exception
    {
        load(ONE_BATCH);
        file(
            "TimeAndWeather-2023-09.csv",
            WEATHER_HEADER,
            "2023-09-01,07:00:00,-3.0,2.0,-3.0,0.0", // different values
            "2023-09-01,08:00:00,11.0,0.0,-2.0,1.5"  // same values
        );
        file(
            "BusStop.csv",
            BUS_STOP_HEADER,
            "00100,Main at Broadway (renamed),49.9,-97.1,Central",
            "10001,Osborne at Mulvey,49.87,-97.14,Central"
        );

        final Map<String, TableStats> stats = load(ONE_BATCH);

        final TableStats weather = stats.get("TimeAndWeather");
        assertEquals(0, weather.inserted);
        assertEquals(2, weather.skippedExisting);
        assertEquals("10.5", text("SELECT Temperature FROM TimeAndWeather WHERE Time = '07:00:00'"));
        assertEquals("0.0", text("SELECT SnowOnGround FROM TimeAndWeather WHERE Time = '07:00:00'"));
        assertEquals(2, count("SELECT COUNT(*) FROM TimeAndWeather"));

        final TableStats stops = stats.get("BusStop");
        assertEquals(2, stops.skippedExisting);
        assertEquals("Main, at Broadway", text("SELECT StopName FROM BusStop WHERE StopNumber = '00100'"));
    }

    @Test
    void aRepeatedKeyWithinTheFilesKeepsTheFirstRow()
        throws Exception
    {
        file(
            "BusStop.csv",
            BUS_STOP_HEADER,
            "00100,First,49.9,-97.1,Central",
            "10001,Osborne at Mulvey,49.87,-97.14,Central",
            "00100,Last,49.9,-97.1,Central"
        );

        final TableStats stops = load(SMALL_BATCH).get("BusStop");

        assertEquals(2, stops.inserted);
        assertEquals(1, stops.skippedExisting);
        assertEquals("First", text("SELECT StopName FROM BusStop WHERE StopNumber = '00100'"));
    }

    @Test
    void anExistingKeyIsSkippedEvenWhenItsOtherValuesBreakAForeignKey()
        throws Exception
    {
        load(ONE_BATCH);
        file(
            "PassUp-2023-09.csv",
            PASS_UP_HEADER,
            "1,Full Bus Pass-Up,2023-09-01,08:15:00,08:00:00,-97.1,49.9,BLUE,Nowhere,Central"
        );

        final TableStats passUp = load(ONE_BATCH).get("PassUp");

        assertEquals(1, passUp.skippedExisting);
        assertEquals(0, passUp.rejected().total());
        assertEquals("Downtown", text("SELECT RouteDestination FROM PassUp WHERE PassUpID = 1"));
    }

    // ---------- rows that break a constraint ----------

    @Test
    void rejectsOnlyThePerformanceRowsThatBreakAConstraint()
        throws Exception
    {
        file(
            "Performance-2023-09.csv",
            PERFORMANCE_HEADER,
            "BLUE,Downtown,00100,2023-09-01,07:00:00,07:31:20,58",
            "BLUE,Downtown,99999,2023-09-01,07:00:00,07:40:00,10",    // stop doesn't exist
            "BLUE,Downtown,00100,2023-09-01,07:00:00,07:45:00,",      // Deviation is a key column
            "BLUE,Downtown,10001,2023-09-01,08:00:00,08:02:00,0",
            "BLUE,Downtown,10001,2023-09-02,08:00:00,08:02:00,0"      // hour not in TimeAndWeather
        );

        final TableStats performance = load(SMALL_BATCH).get("Performance");

        assertEquals(2, performance.inserted);
        assertEquals(3, performance.rejected().total());
        assertEquals(2L, performance.rejected().byReason().get(FOREIGN_KEY_FAILED));
        assertEquals(1L, performance.rejected().byReason().get("NULL primary key: Performance.Deviation"));
        assertEquals(
            "Performance-2023-09.csv:3",
            performance.rejected().samples(FOREIGN_KEY_FAILED).get(0)
        );
        assertEquals(0, count("SELECT COUNT(*) FROM pragma_foreign_key_check"));
    }

    @Test
    void rejectsARowMissingANotNullValue()
        throws Exception
    {
        file(
            "PassUp-2023-09.csv",
            PASS_UP_HEADER,
            // route without destination
            "1,Full Bus Pass-Up,2023-09-01,08:15:00,08:00:00,-97.1,49.9,BLUE,,Central"
        );

        final TableStats passUp = load(SMALL_BATCH).get("PassUp");

        assertEquals(0, passUp.inserted);
        assertEquals(1, passUp.rejected().total());
        assertTrue(
            passUp.rejected().byReason().keySet().iterator().next().startsWith("NOT NULL constraint failed"),
            passUp.rejected().byReason().toString()
        );
    }

    @Test
    void duplicatesAreMatchedOnThePrimaryKeyOnly()
        throws Exception
    {
        // A new Name (the key) with an existing NeighborhoodID breaks UNIQUE: rejected, not skipped.
        file(
            "Neighborhood.csv",
            "Name,NeighborhoodID,Polygon",
            "Central,1,\"POLYGON ((0 0, 1 0, 1 1, 0 0))\"",
            "Downtown,1,\"POLYGON ((0 0, 2 0, 2 2, 0 0))\""
        );

        final TableStats neighborhoods = load(ONE_BATCH).get("Neighborhood");

        assertEquals(1, neighborhoods.inserted);
        assertEquals(0, neighborhoods.skippedExisting);
        assertEquals(
            1L,
            neighborhoods.rejected().byReason().get("UNIQUE constraint failed: Neighborhood.NeighborhoodID")
        );
        assertEquals(0, count("SELECT COUNT(*) FROM Neighborhood WHERE Name = 'Downtown'"));
    }

    @Test
    void rowsWithANullPrimaryKeyAreRejected()
        throws Exception
    {
        file(
            "BusStop.csv",
            BUS_STOP_HEADER,
            "00100,\"Main, at Broadway\",49.9,-97.1,Central",
            "10001,Osborne at Mulvey,49.87,-97.14,Central",
            ",No number,49.0,-97.0,Central"
        );
        file(
            "PassUp-2023-09.csv",
            PASS_UP_HEADER,
            ",Full Bus Pass-Up,2023-09-01,08:15:00,08:00:00,-97.1,49.9,BLUE,Downtown,Central"
        );

        final Map<String, TableStats> stats = load(ONE_BATCH);

        assertEquals(
            1L,
            stats.get("BusStop").rejected().byReason().get("NULL primary key: BusStop.StopNumber")
        );
        assertEquals(
            1L,
            stats.get("PassUp").rejected().byReason().get("NULL primary key: PassUp.PassUpID")
        );
        assertEquals(2, count("SELECT COUNT(*) FROM BusStop"));
        assertEquals(0, count("SELECT COUNT(*) FROM PassUp"));   // no rowid was invented for it
    }

    @Test
    void theKeyCheckRemovesViolationsAlreadyInTheDatabaseAndTheirChildren()
        throws Exception
    {
        load(ONE_BATCH);
        // Rows that only get in with foreign keys off (e.g. an older or manual load).
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA foreign_keys = OFF");
            st.execute("INSERT INTO BusStop VALUES ('20000', 'Orphan stop', 49.0, -97.0, 'Nowhere')");
            st.execute("INSERT INTO StoppedAt VALUES ('BLUE', 'Downtown', '20000')");
            st.execute(
                "INSERT INTO Performance VALUES ('BLUE', 'Downtown', '20000', '2023-09-01',"
                + " '07:00:00', '07:10:00', 5)"
            );
            st.execute(
                "INSERT INTO PassUp VALUES (50, 'Full Bus Pass-Up', '2024-01-01', '08:15:00',"
                + " '08:00:00', -97.1, 49.9, 'BLUE', 'Downtown', 'Central')"
            );
            st.execute("PRAGMA foreign_keys = ON");
        }

        final Map<String, TableStats> stats = load(ONE_BATCH);

        final String orphanStop = "FOREIGN KEY BusStop[NeighborhoodName] -> Neighborhood";
        assertEquals(
            1L,
            stats.get("BusStop").removed().byReason().get(orphanStop)
        );
        assertEquals(
            List.of("20000"),
            stats.get("BusStop").removed().samples(orphanStop)
        );
        assertEquals(
            1L,
            stats.get("StoppedAt").removed().byReason().get("FOREIGN KEY StoppedAt[StopNumber] -> BusStop")
        );
        assertEquals(1, stats.get("Performance").removed().total());
        assertEquals(
            1L,
            stats.get("PassUp").removed().byReason().get("FOREIGN KEY PassUp[Date, Time] -> TimeAndWeather")
        );

        assertEquals(0, count("SELECT COUNT(*) FROM pragma_foreign_key_check"));
        assertEquals(3, count("SELECT COUNT(*) FROM Performance"));
        assertEquals(2, count("SELECT COUNT(*) FROM PassUp"));
        assertEquals(1, count("PRAGMA foreign_keys"), "foreign keys stay on");
    }

    // ---------- file columns ----------

    // name, file, header, row, the file's table, expected exception
    static Stream<Arguments> badColumns() {
        return Stream.of(
            Arguments.of("a column the table doesn't have",
                "BusRoute.csv", "RouteNumber,RouteDestination,Colour", "BLUE,Downtown,blue",
                "BusRoute", UnknownCsvColumnException.class),
            Arguments.of("a missing key column",
                "BusRoute.csv", "RouteNumber", "BLUE",
                "BusRoute", MissingRequiredCsvColumnException.class),
            Arguments.of("a missing NOT NULL weather column",
                "TimeAndWeather-2023-09.csv", "Temperature,Time,Date", "10.5,07:00:00,2023-09-01",
                "TimeAndWeather", MissingRequiredCsvColumnException.class)
        );
    }

    @ParameterizedTest(name = "rejects a file with {0}")
    @MethodSource("badColumns")
    void rejectsAFileWhoseColumnsDoNotFitItsTable(
        final String name,
        final String fileName,
        final String header,
        final String row,
        final String table,
        final Class<? extends Exception> expected
    )
        throws Exception
    {
        file(fileName, header, row);

        assertThrows(
            expected,
            () -> load(ONE_BATCH)
        );
        assertEquals(0, count("SELECT COUNT(*) FROM " + table));
    }

    @Test
    void acceptsColumnsInAnyOrder()
        throws Exception
    {
        file(
            "TimeAndWeather-2023-09.csv",
            "Precipitation,WindChill,SnowOnGround,Temperature,Time,Date",
            "0.4,8.0,0.0,10.5,07:00:00,2023-09-01",
            "1.5,-2.0,0.0,11.0,08:00:00,2023-09-01"
        );

        load(ONE_BATCH);

        assertEquals("10.5", text("SELECT Temperature FROM TimeAndWeather WHERE Time = '07:00:00'"));
        assertEquals("0.4", text("SELECT Precipitation FROM TimeAndWeather WHERE Time = '07:00:00'"));
    }

    // ---------- tables ----------

    @Test
    void aDatabaseWithTablesHasTables()
        throws Exception
    {
        assertTrue(new TransitWeatherLoadLogic(dataDir, ONE_BATCH).hasTables());
    }

    @Test
    void aNewDatabaseHasNoTables(
        @TempDir final Path other
    )
        throws Exception
    {
        try (SqliteDatabase empty = SqliteDatabase.open(other.resolve("empty.db"))) {
            Persistence.use(empty);

            assertFalse(new TransitWeatherLoadLogic(dataDir, ONE_BATCH).hasTables());
        }
    }

    @Test
    void recreatingTheTablesLeavesThemEmpty()
        throws Exception
    {
        load(ONE_BATCH);

        new TransitWeatherLoadLogic(dataDir, ONE_BATCH).recreateTables();

        assertEquals(0, count("SELECT COUNT(*) FROM BusStop"));
        assertEquals(0, count("SELECT COUNT(*) FROM Performance"));
        assertTrue(new TransitWeatherLoadLogic(dataDir, ONE_BATCH).hasTables());
    }

    // ---------- planning ----------

    @Test
    void aDataFolderWithADbFolderPassesTheCheck()
        throws Exception
    {
        new TransitWeatherLoadLogic(dataDir, ONE_BATCH).checkDataFolder();
    }

    @Test
    void aPlannedLoadHasRunNoStepsYet()
        throws Exception
    {
        final Load load = new TransitWeatherLoadLogic(dataDir, ONE_BATCH).planLoad();

        assertFalse(load.finished());
        assertTrue(load.report().tables().isEmpty());
        assertEquals(0, count("SELECT COUNT(*) FROM BusStop"));
    }

    @Test
    void runningAStepDoesThatStepOnly()
        throws Exception
    {
        final LoadLogic loads = new TransitWeatherLoadLogic(dataDir, ONE_BATCH);
        final Load planned = loads.planLoad();

        final Load next = loads.runNextStep(planned);

        assertEquals(planned.remaining().subList(1, planned.remaining().size()), next.remaining());
    }

    @Test
    void skipsTablesThatHaveNoFiles()
        throws Exception
    {
        for (String name : new String[]{"PassUp-2023-09.csv", "Performance-2023-09.csv"}) {
            Files.delete(db.resolve(name));
        }

        final Map<String, TableStats> stats = load(ONE_BATCH);

        assertEquals(0, stats.get("Performance").filesRead);
        assertEquals(0, count("SELECT COUNT(*) FROM Performance"));
        assertEquals(2, count("SELECT COUNT(*) FROM StoppedAt"));
        assertFalse(stats.get("CategoryLookUp").filesRead > 0);
    }

    @Test
    void requiresTheSchemaToExist(
        @TempDir final Path other
    )
        throws Exception
    {
        try (SqliteDatabase empty = SqliteDatabase.open(other.resolve("empty.db"))) {
            Persistence.use(empty);
            assertThrows(
                IllegalStateException.class,
                () -> new TransitWeatherLoadLogic(dataDir, ONE_BATCH).planLoad()
            );
        }
    }

    @Test
    void rejectsAForeignKeyToATableTheDatabaseDoesNotHave()
        throws Exception
    {
        try (Statement st = connection.createStatement()) {
            st.execute(
                "CREATE TABLE Orphan (Id INTEGER PRIMARY KEY,"
                + " Missing TEXT REFERENCES NoSuchTable (Name))"
            );
        }

        assertThrows(
            ForeignKeyToMissingTableException.class,
            () -> load(ONE_BATCH)
        );
    }

    @Test
    void plansEachTableParentsFirstThenTheKeyCheckThenIndexes()
        throws Exception
    {
        final List<LoadStep> steps = new TransitWeatherLoadLogic(dataDir, ONE_BATCH).planLoad().remaining();

        final List<String> seen = new ArrayList<>();
        for (LoadStep step : steps.subList(0, steps.size() - 2)) {
            final LoadTableStep table = (LoadTableStep) step;
            for (String parent : table.table().references) {
                assertTrue(
                    seen.contains(parent),
                    table.table().name + " is ordered before its parent " + parent
                );
            }
            seen.add(table.table().name);
        }

        assertEquals(TABLES, seen.size());
        assertTrue(steps.get(steps.size() - 2) instanceof ForeignKeyCleanupStep);
        assertTrue(steps.get(steps.size() - 1) instanceof IndexStep);
    }

    @Test
    void aTableWithFilesButNoPrimaryKeyIsReportedBeforeAnythingIsWritten()
        throws Exception
    {
        try (Statement st = connection.createStatement()) {
            st.execute("CREATE TABLE NoKey (A TEXT)");
        }
        file("NoKey.csv", "A", "x");

        assertThrows(
            TableWithoutPrimaryKeyException.class,
            () -> new TransitWeatherLoadLogic(dataDir, ONE_BATCH).planLoad()
        );
        assertEquals(0, count("SELECT COUNT(*) FROM BusRoute"));
    }

    @Test
    void aMissingDataFolderIsReported(
        @TempDir final Path empty
    ) {
        assertThrows(
            MissingDbDirectoryException.class,
            () -> new TransitWeatherLoadLogic(empty, ONE_BATCH).checkDataFolder()
        );
        assertThrows(
            MissingDbDirectoryException.class,
            () -> new TransitWeatherLoadLogic(empty, ONE_BATCH).planLoad()
        );
    }
}
