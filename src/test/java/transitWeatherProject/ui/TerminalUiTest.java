package transitWeatherProject.ui;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import transitWeatherProject.TestUtils;
import transitWeatherProject.app.TransitWeatherApplication;
import transitWeatherProject.logic.TransitWeatherLoadLogic;
import transitWeatherProject.logic.TransitWeatherQueryLogic;
import transitWeatherProject.persistence.sqlite.SqliteDatabase;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Statement;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static transitWeatherProject.TestUtils.openDatabase;

/**
 * Drives the terminal interface with typed input against a small SQLite database.
 */
class TerminalUiTest {

    private static final int ROW_LIMIT = 25;
    private static final int BATCH_SIZE = 1000;
    // Quits from the main menu before doing anything, which creates the empty tables.
    private static final String QUIT = "q\n";

    @TempDir
    Path dir;
    SqliteDatabase database;

    @BeforeEach
    void setUp()
        throws Exception
    {
        database = openDatabase(dir);
    }

    @AfterEach
    void tearDown()
        throws Exception
    {
        database.close();
    }

    // Whether a session finished normally, and everything it printed.
    private record Session(
        boolean finished,
        String output
    ) {
    }

    // Runs the interface with the given typed input.
    private Session type(
        final String input
    )
        throws Exception
    {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        final PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        final TransitWeatherApplication app = new TransitWeatherApplication(
            new TransitWeatherQueryLogic(ROW_LIMIT),
            new TransitWeatherLoadLogic(dir.resolve("data"), BATCH_SIZE)
        );
        final BufferedReader in = new BufferedReader(new StringReader(input));
        final boolean finished = new TerminalUi(app, in, out, "SQLite test.db").run();
        return new Session(finished, bytes.toString(StandardCharsets.UTF_8));
    }

    // Creates the tables, then inserts one neighbourhood and one stop in it.
    private void createTablesWithAStop()
        throws Exception
    {
        type(QUIT);
        try (Statement st = database.connection().createStatement()) {
            st.execute("INSERT INTO Neighborhood VALUES ('Central', 1, 'POLYGON EMPTY')");
            st.execute("INSERT INTO BusStop VALUES ('10001', 'Main at First', 49.9, -97.1, 'Central')");
        }
    }

    // Returns the number of rows in a table.
    private long rows(
        final String table
    )
        throws Exception
    {
        return TestUtils.count(database.connection(), "SELECT COUNT(*) FROM " + table);
    }

    // Writes a table's rows both as a single file and as monthly files.
    private void writeConflictingFiles()
        throws Exception
    {
        final Path db = Files.createDirectories(dir.resolve("data").resolve("db"));
        Files.writeString(db.resolve("BusRoute.csv"), "RouteNumber,RouteDestination\n11,Downtown\n");
        Files.writeString(db.resolve("BusRoute-2023-01.csv"), "RouteNumber,RouteDestination\n11,Downtown\n");
    }

    // ---------- the header and the menu ----------

    @Test
    void theHeaderNamesTheDatabaseAndThePeriodItHasDataFor()
        throws Exception
    {
        final Session session = type(QUIT);

        assertTrue(session.output().startsWith(" Transit & Weather Database · Winnipeg"), session.output());
        assertTrue(session.output().contains(" SQLite test.db · Dates: none yet"), session.output());
        assertTrue(session.output().contains("Goodbye."), session.output());
    }

    @Test
    void theHeaderShowsTheFirstAndLastDateOnceThereIsData()
        throws Exception
    {
        type(QUIT);
        try (Statement st = database.connection().createStatement()) {
            st.execute(
                "INSERT INTO TimeAndWeather (Date, Time, Temperature, SnowOnGround, WindChill, Precipitation)"
                + " VALUES ('2023-09-01', '08:00:00', 10, 0, 10, 0), ('2024-04-30', '08:00:00', 5, 0, 5, 0)"
            );
        }

        final Session session = type(QUIT);

        assertTrue(
            session.output().contains(" SQLite test.db · Dates: 2023-09-01 to 2024-04-30"),
            session.output()
        );
    }

    @Test
    void anEmptyAnswerAsksAgainWithoutShowingTheMenuAgain()
        throws Exception
    {
        final Session session = type("\n\nq\n");

        assertEquals(1, session.output().split("\\[q\\] Quit", -1).length - 1, session.output());
        assertTrue(session.output().contains("Goodbye."), session.output());
    }

    @Test
    void aDestructiveChoiceNeedsTheWholeWord()
        throws Exception
    {
        createTablesWithAStop();

        final Session session = type("del\nREPOPULATE\nno\nq\n");

        assertTrue(
            session.output().contains("  Unknown option: 'del'. Enter r, b, a, repopulate, delete, h, or q."),
            session.output()
        );
        assertTrue(session.output().contains("Repopulating from the data folder"), session.output());
        assertEquals(1, rows("BusStop"));
    }

    // ---------- queries ----------

    @Test
    void aNewDatabaseGetsEmptyTablesSoQueriesRun()
        throws Exception
    {
        final Session session = type("b\n4\n\n\n\nq\n");

        assertTrue(session.finished());
        assertTrue(session.output().contains("Running query..."), session.output());
        assertTrue(session.output().contains("Query Success: no rows match"), session.output());
    }

    // name, typed input, expected message
    static Stream<Arguments> badInputs() {
        return Stream.of(
            Arguments.of("menu option",
                "x\nq\n",
                "  Unknown option: 'x'. Enter r, b, a, repopulate, delete, h, or q."),
            Arguments.of("table number",
                "b\n9\n\nq\n",
                "  Invalid choice: Enter a number from 1 to 8, or press Enter to go back."),
            Arguments.of("stop not in the data",
                "b\n4\n\n99999\n\n\nq\n",
                "  Invalid stop number: \"99999\" isn't in the data."),
            Arguments.of("category not in the data",
                "r\n8\n\n\npeak\nPeak\n\n\n\n\nq\n",
                "\"peak\" isn't in the data. Choose one of: Off-Peak, Peak."),
            Arguments.of("impossible date",
                "b\n6\n2023-02-30\n2023-01-01\n\n\n\nq\n",
                "  Invalid first date: That isn't a date."),
            Arguments.of("cutoff below its minimum",
                "r\n10\n-1\n\n\n\n\n\n\n\n\nq\n",
                "below the smallest allowed value, 0.")
        );
    }

    @ParameterizedTest(name = "explains a bad {0}")
    @MethodSource("badInputs")
    void aBadAnswerIsExplainedAndAskedAgain(
        final String name,
        final String input,
        final String message
    )
        throws Exception
    {
        createTablesWithAStop();

        final Session session = type(input);

        assertTrue(session.output().contains(message), session.output());
        assertTrue(session.finished());
    }

    @Test
    void theQueryRunsOnceTheAnswerIsCorrected()
        throws Exception
    {
        createTablesWithAStop();

        final Session session = type("b\n4\n\n99999\n\n\nq\n");

        assertTrue(session.output().contains("Query Success: 1 row ("), session.output());
    }

    @Test
    void aSingleRowIsShownInFull()
        throws Exception
    {
        createTablesWithAStop();

        final Session session = type("b\n4\n\n10001\n\nq\n");

        assertTrue(session.output().contains("  StopName          Main at First"), session.output());
        assertTrue(session.output().contains("Query Success: 1 row ("), session.output());
    }

    // ---------- deleting and loading ----------

    @Test
    void deletingAsksAgainUntilTheAnswerIsYesOrNo()
        throws Exception
    {
        createTablesWithAStop();

        final Session session = type("delete\ny\nno\nq\n");

        assertTrue(session.output().contains("  Invalid answer: Type yes or no."), session.output());
        assertTrue(session.output().contains("Nothing was changed."), session.output());
        assertEquals(1, rows("BusStop"));
    }

    @Test
    void deletingWithAYesEmptiesTheTables()
        throws Exception
    {
        createTablesWithAStop();

        final Session session = type("delete\nyes\nq\n");

        assertTrue(session.output().contains("Delete Success: all data was deleted"), session.output());
        assertTrue(session.output().contains("Delete completed successfully"), session.output());
        assertTrue(session.output().contains(" SQLite test.db · Dates: none yet"), session.output());
        assertEquals(0, rows("BusStop"));
    }

    @Test
    void addingDataAsksFirst()
        throws Exception
    {
        createTablesWithAStop();
        writeConflictingFiles();

        final Session session = type("a\nno\nq\n");

        assertTrue(session.output().contains("Adding new data from the data folder"), session.output());
        assertTrue(session.output().contains("Nothing was changed."), session.output());
        assertFalse(session.output().contains("Failure"), session.output());
    }

    @Test
    void aMissingDataFolderStopsTheApplicationBeforeAnythingIsDeleted()
        throws Exception
    {
        createTablesWithAStop();

        final Session session = type("repopulate\nyes\nq\n");

        assertFalse(session.finished());
        assertTrue(
            session.output().contains("Repopulate Failure: The data folder has no db folder"),
            session.output()
        );
        assertFalse(session.output().contains("Delete Success"), session.output());
        assertEquals(1, rows("BusStop"));
    }

    @Test
    void aFailedRepopulateSaysTheEarlierDataIsGone()
        throws Exception
    {
        createTablesWithAStop();
        writeConflictingFiles();

        final Session session = type("repopulate\nyes\nq\n");

        assertTrue(session.finished());
        assertTrue(session.output().contains("  The earlier data is gone"), session.output());
        assertTrue(session.output().contains("Repopulate completed with failures"), session.output());
        assertFalse(session.output().contains("were kept"), session.output());
        assertEquals(0, rows("BusStop"));
    }

    @Test
    void aFailedAddSaysTheExistingDataWasKept()
        throws Exception
    {
        createTablesWithAStop();
        writeConflictingFiles();

        final Session session = type("a\nyes\nq\n");

        assertTrue(session.output().contains("were kept"), session.output());
        assertFalse(session.output().contains("deleted"), session.output());
        assertEquals(1, rows("BusStop"));
    }

    // ---------- input ----------

    @Test
    void theEndOfInputQuits()
        throws Exception
    {
        final Session session = type("r\n1\n");

        assertTrue(session.finished());
    }
}
