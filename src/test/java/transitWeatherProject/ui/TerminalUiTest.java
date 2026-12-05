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
    private static final String QUIT = "0\n";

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
        final boolean finished = new TerminalUi(app, new BufferedReader(new StringReader(input)), out).run();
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

    // ---------- queries ----------

    @Test
    void aNewDatabaseGetsEmptyTablesSoQueriesRun()
        throws Exception
    {
        final Session session = type("2\n4\n\n\n0\n0\n");

        assertTrue(session.finished());
        assertTrue(session.output().contains("Running query..."), session.output());
        assertTrue(session.output().contains("No rows match."), session.output());
    }

    // name, typed input, expected message
    static Stream<Arguments> badInputs() {
        return Stream.of(
            Arguments.of("menu choice",
                "7\nabc\n0\n",
                "    That isn't one of the choices. Enter a number from 0 to 6."),
            Arguments.of("stop not in the data",
                "2\n4\n\n99999\n\n0\n0\n",
                "\"99999\" isn't in the data."),
            Arguments.of("category not in the data",
                "1\n8\n\n\npeak\nPeak\n\n\n\n0\n0\n",
                "\"peak\" isn't in the data. Choose one of: Off-Peak, Peak."),
            Arguments.of("impossible date",
                "2\n6\n2023-02-30\n2023-01-01\n\n\n0\n0\n",
                "That isn't a date."),
            Arguments.of("cutoff below its minimum",
                "1\n10\n-1\n\n\n\n\n\n\n\n0\n0\n",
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
    void theQueryRunsOnceTheAnswerIsCorrectedAndStatusLinesAreNotIndented()
        throws Exception
    {
        createTablesWithAStop();

        final Session session = type("2\n4\n\n99999\n\n0\n0\n");

        assertTrue(session.output().contains("Running query..."), session.output());
        assertFalse(session.output().contains("    Running query..."), session.output());
    }

    @Test
    void aSingleRowIsShownInFull()
        throws Exception
    {
        createTablesWithAStop();

        final Session session = type("2\n4\n\n10001\n0\n0\n");

        assertTrue(session.output().contains("  StopName          Main at First"), session.output());
        assertTrue(session.output().contains("1 row."), session.output());
    }

    // ---------- deleting and loading ----------

    @Test
    void deletingAsksAgainUntilTheAnswerIsYesOrNo()
        throws Exception
    {
        createTablesWithAStop();

        final Session session = type("3\ny\nno\n0\n");

        assertTrue(session.output().contains("    Type yes or no."), session.output());
        assertTrue(session.output().contains("Nothing was deleted."), session.output());
        assertEquals(1, rows("BusStop"));
    }

    @Test
    void deletingWithAYesEmptiesTheTables()
        throws Exception
    {
        createTablesWithAStop();

        final Session session = type("3\nyes\n0\n");

        assertTrue(session.output().contains("All data was deleted."), session.output());
        assertEquals(0, rows("BusStop"));
    }

    @Test
    void aMissingDataFolderStopsTheApplicationBeforeAnythingIsDeleted()
        throws Exception
    {
        createTablesWithAStop();

        final Session session = type("4\nyes\n0\n");

        assertFalse(session.finished());
        assertTrue(session.output().contains("The data folder has no db folder"), session.output());
        assertFalse(session.output().contains("Deleting all data"), session.output());
        assertFalse(session.output().contains("All data was deleted"), session.output());
        assertEquals(1, rows("BusStop"));
    }

    @Test
    void aFailedRepopulateSaysTheEarlierDataIsGone()
        throws Exception
    {
        createTablesWithAStop();
        writeConflictingFiles();

        final Session session = type("4\nyes\n0\n");

        assertTrue(session.finished());
        assertTrue(session.output().contains("The earlier data is gone"), session.output());
        assertFalse(session.output().contains("were kept"), session.output());
        assertEquals(0, rows("BusStop"));
    }

    @Test
    void aFailedAddSaysTheExistingDataWasKept()
        throws Exception
    {
        createTablesWithAStop();
        writeConflictingFiles();

        final Session session = type("5\nyes\n0\n");

        assertTrue(session.output().contains("were kept"), session.output());
        assertFalse(session.output().contains("deleted"), session.output());
        assertEquals(1, rows("BusStop"));
    }

    // ---------- messages and input ----------

    @Test
    void anErrorIsJoinedIntoOneLineAndCutShort() {
        final String message = Messages.oneLine(
            "The database said:\n  something went wrong " + "x".repeat(200)
        );

        assertEquals(Messages.MAX_LENGTH - Messages.INDENT.length(), message.length());
        assertTrue(
            message.startsWith("The database said: something went wrong x") && message.endsWith("...")
        );
    }

    @Test
    void anErrorIsIndentedAndRedOnlyInATerminal() {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        final PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);

        new Messages(out, true).error("That isn't a date.");
        Messages.forOutput(out).error("Plain.");

        assertEquals(
            "\u001B[31m    That isn't a date.\u001B[0m" + System.lineSeparator()
            + "    Plain." + System.lineSeparator(),
            bytes.toString(StandardCharsets.UTF_8)
        );
    }

    @Test
    void theEndOfInputQuits()
        throws Exception
    {
        final Session session = type("1\n1\n");

        assertTrue(session.finished());
    }
}
