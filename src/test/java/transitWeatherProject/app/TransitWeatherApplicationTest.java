package transitWeatherProject.app;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import transitWeatherProject.logic.LoadLogic;
import transitWeatherProject.logic.QueryLogic;
import transitWeatherProject.logic.domain.DataPeriod;
import transitWeatherProject.logic.domain.IndexStep;
import transitWeatherProject.logic.domain.Load;
import transitWeatherProject.logic.domain.LoadReport;
import transitWeatherProject.logic.domain.ParameterSpec;
import transitWeatherProject.logic.domain.ParameterType;
import transitWeatherProject.logic.domain.PreparedQuery;
import transitWeatherProject.logic.domain.QueryEntry;
import transitWeatherProject.logic.domain.QueryResult;
import transitWeatherProject.logic.load.datafiles.exceptions.MissingDbDirectoryException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks the application's flows against stand-ins for the query and load logic.
 */
class TransitWeatherApplicationTest {

    private static final QueryEntry ENTRY = new QueryEntry("Q01", "First query");
    private static final ParameterSpec DATE =
        new ParameterSpec("StartDate", "First date", ParameterType.DATE);
    private static final PreparedQuery QUERY = new PreparedQuery(
        "Q01",
        "First query",
        "",
        "SELECT ?",
        List.of(DATE),
        Arrays.asList((Object) null),
        List.of(0, PreparedQuery.ROW_LIMIT)
    );
    private static final QueryResult RESULT = new QueryResult(List.of("A"), List.of(List.of("1")), false);
    private static final Load PLANNED = new Load(List.of(new IndexStep()), new LoadReport(List.of()));
    private static final Load DONE = new Load(List.of(), new LoadReport(List.of()));

    StandInQueries queries;
    StandInLoads loads;
    Application app;

    // Answers every query call with fixed values.
    private static final class StandInQueries implements QueryLogic {

        @Override
        public List<QueryEntry> predefinedQueries() {
            return List.of(ENTRY);
        }

        @Override
        public List<QueryEntry> browseQueries() {
            return List.of(new QueryEntry("BrowseBusStop", "BusStop"));
        }

        @Override
        public PreparedQuery prepare(
            final String queryId
        ) {
            return QUERY;
        }

        @Override
        public PreparedQuery withInput(
            final PreparedQuery query,
            final int parameter,
            final String input
        ) {
            return query.withValue(parameter, LocalDate.parse(input));
        }

        @Override
        public List<String> knownValues(
            final ParameterSpec parameter,
            final int limit
        ) {
            return List.of("Off-Peak", "Peak").subList(0, Math.min(limit, 2));
        }

        @Override
        public Object dataEnd(
            final ParameterSpec parameter,
            final boolean last
        ) {
            return (last) ? LocalDate.of(2025, 4, 30) : LocalDate.of(2023, 9, 1);
        }

        @Override
        public Optional<DataPeriod> dataPeriod() {
            return Optional.of(new DataPeriod(LocalDate.of(2023, 9, 1), LocalDate.of(2025, 4, 30)));
        }

        @Override
        public QueryResult run(
            final PreparedQuery query
        ) {
            return RESULT;
        }
    }

    // Stands in for the database's tables and the data folder, and remembers what it was asked.
    private static final class StandInLoads implements LoadLogic {

        private final List<String> calls = new ArrayList<>();
        private boolean tables;
        private boolean dataFolder = true;

        @Override
        public void checkDataFolder()
            throws MissingDbDirectoryException
        {
            if (!dataFolder) {
                throw new MissingDbDirectoryException();
            }
        }

        @Override
        public boolean hasTables() {
            return tables;
        }

        @Override
        public void recreateTables() {
            calls.add("recreateTables");
            tables = true;
        }

        @Override
        public Load planLoad() {
            calls.add("planLoad");
            return PLANNED;
        }

        @Override
        public Load runNextStep(
            final Load load
        ) {
            calls.add("runNextStep");
            return DONE;
        }
    }

    @BeforeEach
    void setUp() {
        queries = new StandInQueries();
        loads = new StandInLoads();
        app = new TransitWeatherApplication(queries, loads);
    }

    // ---------- queries ----------

    @Test
    void listsTheMenusQueries()
        throws Exception
    {
        assertEquals(List.of(ENTRY), app.predefinedQueries());
        assertEquals(List.of("BrowseBusStop"), app.browseQueries().stream().map(QueryEntry::id).toList());
    }

    @Test
    void opensTheQueryOfAMenuEntry()
        throws Exception
    {
        assertSame(QUERY, app.open(ENTRY));
    }

    @Test
    void setsAParameterFromWhatTheUserTyped()
        throws Exception
    {
        final PreparedQuery entered = app.enter(QUERY, 0, "2024-01-31");

        assertEquals(LocalDate.of(2024, 1, 31), entered.values().getFirst());
    }

    @Test
    void listsTheValuesATextParameterMayTake()
        throws Exception
    {
        assertEquals(List.of("Off-Peak"), app.knownValues(DATE, 1));
    }

    @Test
    void findsTheFirstAndLastDateInTheData()
        throws Exception
    {
        assertEquals(LocalDate.of(2023, 9, 1), app.dataEnd(DATE, false));
        assertEquals(LocalDate.of(2025, 4, 30), app.dataEnd(DATE, true));
    }

    @Test
    void runsAQuery()
        throws Exception
    {
        assertSame(RESULT, app.run(QUERY));
    }

    // ---------- tables ----------

    @Test
    void createsTheTablesWhenTheDatabaseHasNone()
        throws Exception
    {
        app.createTablesIfMissing();

        assertTrue(loads.hasTables());
    }

    @Test
    void leavesExistingTablesAlone()
        throws Exception
    {
        loads.tables = true;

        app.createTablesIfMissing();

        assertFalse(loads.calls.contains("recreateTables"));
    }

    @Test
    void deletingAllDataEmptiesTheTables()
        throws Exception
    {
        loads.tables = true;

        app.deleteAllData();

        assertEquals(List.of("recreateTables"), loads.calls);
    }

    // ---------- loads ----------

    @Test
    void repopulatingEmptiesTheDatabaseAndPlansALoad()
        throws Exception
    {
        loads.tables = true;

        final Load load = app.startRepopulate();

        assertSame(PLANNED, load);
        assertTrue(loads.calls.contains("recreateTables"));
        assertTrue(loads.calls.indexOf("recreateTables") < loads.calls.indexOf("planLoad"));
    }

    @Test
    void addingDataPlansALoadIntoTheDataAlreadyThere()
        throws Exception
    {
        loads.tables = true;

        final Load load = app.startAddingData();

        assertSame(PLANNED, load);
        assertFalse(loads.calls.contains("recreateTables"));
    }

    @Test
    void aMissingDataFolderIsReportedWhenALoadStarts() {
        loads.dataFolder = false;

        assertThrows(
            MissingDbDirectoryException.class,
            () -> app.startRepopulate()
        );
        assertThrows(
            MissingDbDirectoryException.class,
            () -> app.startAddingData()
        );
    }

    @Test
    void runsTheNextStepOfALoad()
        throws Exception
    {
        assertSame(DONE, app.runNextStep(PLANNED));
    }
}
