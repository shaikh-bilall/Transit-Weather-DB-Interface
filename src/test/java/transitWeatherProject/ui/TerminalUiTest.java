package transitWeatherProject.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import transitWeatherProject.app.TransitWeatherApplication;
import transitWeatherProject.logic.TransitWeatherLoadLogic;
import transitWeatherProject.logic.TransitWeatherQueryLogic;
import transitWeatherProject.persistence.Persistence;
import transitWeatherProject.persistence.sqlite.SqliteDatabase;

/** Drives the terminal interface with typed input against a small SQLite database. */
class TerminalUiTest {

    @TempDir
    Path dir;
    SqliteDatabase database;

    @BeforeEach
    void setUp() throws Exception {
        database = SqliteDatabase.open(dir.resolve("test.db"));
        Persistence.use(database);
    }

    @AfterEach
    void tearDown() throws Exception {
        database.close();
    }

    private record Session(boolean finished, String output) {
    }

    private Session type(String input) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        TransitWeatherApplication app = new TransitWeatherApplication(new TransitWeatherQueryLogic(25),
                new TransitWeatherLoadLogic(dir.resolve("data"), 1000));
        boolean finished = new TerminalUi(app, new BufferedReader(new StringReader(input)), out).run();
        return new Session(finished, bytes.toString(StandardCharsets.UTF_8));
    }

    private void insertStop() throws Exception {
        try (Statement st = database.connection().createStatement()) {
            st.execute("INSERT INTO Neighborhood VALUES ('Central', 1, 'POLYGON EMPTY')");
            st.execute("INSERT INTO BusStop VALUES ('10001', 'Main at First', 49.9, -97.1, 'Central')");
        }
    }

    private long rows(String table) throws Exception {
        try (Statement st = database.connection().createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    @Test
    void aNewDatabaseGetsEmptyTablesSoQueriesRun() throws Exception {
        Session session = type("2\n4\n\n\n0\n0\n");
        assertTrue(session.finished());
        assertTrue(session.output().contains("Running query..."), session.output());
        assertTrue(session.output().contains("No rows match."), session.output());
    }

    @Test
    void badMenuChoicesAndValuesAreExplainedAndAskedAgain() throws Exception {
        type("0\n");
        insertStop();
        Session session = type("7\nabc\n2\n4\n\n99999\n\n0\n0\n");
        assertTrue(session.output().contains("    That isn't one of the choices. Enter a number from 0 to 6."),
                session.output());
        assertTrue(session.output().contains("\"99999\" isn't in the data."), session.output());
        assertTrue(session.output().contains("Running query..."), session.output());
        assertFalse(session.output().contains("    Running query..."), session.output());
        assertTrue(session.finished());

        Session category = type("1\n8\n\n\npeak\nPeak\n\n\n\n0\n0\n");
        assertTrue(category.output().contains("\"peak\" isn't in the data. Choose one of: Off-Peak, Peak."),
                category.output());

        Session dates = type("2\n6\n2023-02-30\n2023-01-01\n\n\n0\n0\n");
        assertTrue(dates.output().contains("That isn't a date."), dates.output());
        assertTrue(dates.output().contains("Running query..."), dates.output());

        Session cutoff = type("1\n10\n-1\n\n\n\n\n\n\n\n0\n0\n");
        assertTrue(cutoff.output().contains("below the smallest allowed value, 0."), cutoff.output());
    }

    @Test
    void aSingleRowIsShownInFull() throws Exception {
        type("0\n");
        insertStop();
        Session session = type("2\n4\n\n10001\n0\n0\n");
        assertTrue(session.output().contains("  StopName          Main at First"), session.output());
        assertTrue(session.output().contains("1 row."), session.output());
    }

    @Test
    void deletingNeedsAYes() throws Exception {
        type("0\n");
        insertStop();
        Session unclear = type("3\ny\nno\n0\n");
        assertTrue(unclear.output().contains("    Type yes or no."), unclear.output());
        assertTrue(unclear.output().contains("Nothing was deleted."), unclear.output());
        assertEquals(1, rows("BusStop"));
        Session session = type("3\nyes\n0\n");
        assertTrue(session.output().contains("All data was deleted."), session.output());
        assertEquals(0, rows("BusStop"));
    }

    @Test
    void aMissingDataFolderStopsTheApplicationBeforeAnythingIsDeleted() throws Exception {
        type("0\n");
        insertStop();
        Session session = type("4\nyes\n0\n");
        assertFalse(session.finished());
        assertTrue(session.output().contains("The data folder has no db folder"), session.output());
        assertFalse(session.output().contains("Deleting all data"), session.output());
        assertFalse(session.output().contains("All data was deleted"), session.output());
        assertEquals(1, rows("BusStop"));
    }

    private void writeConflictingFiles() throws Exception {
        Path db = Files.createDirectories(dir.resolve("data").resolve("db"));
        Files.writeString(db.resolve("BusRoute.csv"), "RouteNumber,RouteDestination\n11,Downtown\n");
        Files.writeString(db.resolve("BusRoute-2023-01.csv"), "RouteNumber,RouteDestination\n11,Downtown\n");
    }

    @Test
    void aFailedRepopulateSaysTheEarlierDataIsGone() throws Exception {
        type("0\n");
        insertStop();
        writeConflictingFiles();
        Session session = type("4\nyes\n0\n");
        assertTrue(session.finished());
        assertTrue(session.output().contains("The earlier data is gone"), session.output());
        assertFalse(session.output().contains("were kept"), session.output());
        assertEquals(0, rows("BusStop"));
    }

    @Test
    void aFailedAddSaysTheExistingDataWasKept() throws Exception {
        type("0\n");
        insertStop();
        writeConflictingFiles();
        Session session = type("5\nyes\n0\n");
        assertTrue(session.output().contains("were kept"), session.output());
        assertFalse(session.output().contains("deleted"), session.output());
        assertEquals(1, rows("BusStop"));
    }

    @Test
    void anErrorIsOneIndentedLineAndRedOnlyInATerminal() {
        String message = Messages.oneLine("The database said:\n  something went wrong " + "x".repeat(200));
        assertEquals(Messages.MAX_LENGTH - Messages.INDENT.length(), message.length());
        assertTrue(message.startsWith("The database said: something went wrong x") && message.endsWith("..."));

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        new Messages(out, true).error("That isn't a date.");
        Messages.forOutput(out).error("Plain.");
        assertEquals("\u001B[31m    That isn't a date.\u001B[0m" + System.lineSeparator() + "    Plain."
                + System.lineSeparator(), bytes.toString(StandardCharsets.UTF_8));
    }

    @Test
    void theEndOfInputQuits() throws Exception {
        Session session = type("1\n1\n");
        assertTrue(session.finished());
    }
}
