package transitWeatherProject.logic;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import transitWeatherProject.TestUtils;
import transitWeatherProject.logic.domain.ParameterType;
import transitWeatherProject.logic.domain.PreparedQuery;
import transitWeatherProject.logic.domain.QueryEntry;
import transitWeatherProject.logic.domain.QueryResult;
import transitWeatherProject.logic.exceptions.EndDateBeforeDataException;
import transitWeatherProject.logic.exceptions.StartDateAfterDataException;
import transitWeatherProject.logic.exceptions.ValueNotInDataException;
import transitWeatherProject.persistence.sqlite.SqliteDatabase;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static transitWeatherProject.TestUtils.INSERT_WEATHER;
import static transitWeatherProject.TestUtils.openDatabaseWithTables;

/**
 * Runs every query the menus offer against a small SQLite database.
 */
class CatalogueQueriesTest {

    private static final int ROW_LIMIT = 25;
    private static final int STAGE_5_QUERIES = 25;
    private static final int KNOWN_VALUES_LIMIT = 7;

    // Q07: stops served by routes
    private static final int STOPS_ROUTE_NUMBER = 0;
    private static final int STOPS_NEIGHBORHOOD = 3;
    // Q08: weather and observations in a period
    private static final int WEATHER_START_DATE = 0;
    private static final int WEATHER_END_DATE = 1;
    private static final int WEATHER_CATEGORY = 2;

    private static final Map<String, String> FILTER_VALUES = Map.of(
        "RouteNumber", "11",
        "RouteDestination", "Downtown",
        "StopNumber", "10001",
        "Neighborhood", "Central",
        "Category", "Peak",
        "PassUpType", "Full Bus Pass-Up"
    );

    @TempDir
    Path dir;
    SqliteDatabase database;
    QueryLogic queries;

    @BeforeEach
    void setUp()
        throws Exception
    {
        database = openDatabaseWithTables(dir);
        try (Statement st = database.connection().createStatement()) {
            st.execute(
                INSERT_WEATHER
                + "('2022-12-01', '08:00:00', -10.0, 4.0, -17.0, 0.0),"
                + " ('2022-12-01', '19:00:00', -12.0, 4.0, -12.0, 1.2),"
                + " ('2023-01-10', '08:00:00', -20.0, 0.0, -28.0, 0.0),"
                + " ('2023-01-10', '09:00:00', -19.0, 0.0, -19.0, 0.0)"
            );
            st.execute(
                "INSERT INTO Neighborhood VALUES ('Central', 1, 'POLYGON EMPTY'),"
                + " ('Quiet', 2, 'POLYGON EMPTY')"
            );
            st.execute(
                "INSERT INTO BusStop VALUES ('10001', 'Main at First', 49.9, -97.1, 'Central'),"
                + " ('10002', 'Main at Second', 49.91, -97.1, 'Quiet')"
            );
            st.execute("INSERT INTO BusRoute VALUES ('11', 'Downtown'), ('11', 'Polo Park')");
            st.execute(
                "INSERT INTO StoppedAt VALUES ('11', 'Downtown', '10001'),"
                + " ('11', 'Polo Park', '10002')"
            );
            st.execute(
                "INSERT INTO Performance VALUES"
                + " ('11', 'Downtown', '10001', '2022-12-01', '08:00:00', '08:10:00', -120),"
                + " ('11', 'Downtown', '10001', '2022-12-01', '19:00:00', '19:05:00', 30),"
                + " ('11', 'Downtown', '10001', '2023-01-10', '08:00:00', '08:10:00', -60),"
                + " ('11', 'Downtown', '10001', '2023-01-10', '09:00:00', '09:10:00', 0)"
            );
            st.execute(
                "INSERT INTO PassUp VALUES"
                + " (1, 'Full Bus Pass-Up', '2022-12-01', '08:15:00', '08:00:00',"
                + " -97.1, 49.9, '11', 'Downtown', 'Central'),"
                + " (2, 'Full Bus Pass-Up', '2023-01-10', '08:30:00', '08:00:00',"
                + " -97.2, 49.8, '11', 'Polo Park', 'Quiet')"
            );
        }
        queries = new TransitWeatherQueryLogic(ROW_LIMIT);
    }

    @AfterEach
    void tearDown()
        throws Exception
    {
        database.close();
    }

    // Every predefined and browse query's identifier.
    static Stream<String> queryIds()
        throws Exception
    {
        return TestUtils.everyQueryId().stream();
    }

    // ---------- every query ----------

    @Test
    void theMenusListEveryStage5QueryAndEveryTable()
        throws Exception
    {
        assertEquals(STAGE_5_QUERIES, queries.predefinedQueries().size());
        assertEquals(
            List.of(
                "BrowseCategoryLookUp", "BrowseNeighborhood", "BrowseBusRoute", "BrowseBusStop",
                "BrowseStoppedAt", "BrowseTimeAndWeather", "BrowsePerformance", "BrowsePassUp"
            ),
            queries.browseQueries().stream().map(QueryEntry::id).toList()
        );
    }

    @ParameterizedTest(name = "runs with its defaults: {0}")
    @MethodSource("queryIds")
    void aQueryRunsWithItsDefaults(
        final String queryId
    )
        throws Exception
    {
        final QueryResult result = queries.run(queries.prepare(queryId));

        assertFalse(result.columns().isEmpty(), queryId);
    }

    @ParameterizedTest(name = "runs with every filter set: {0}")
    @MethodSource("queryIds")
    void aQueryRunsWithEveryFilterSet(
        final String queryId
    )
        throws Exception
    {
        PreparedQuery query = queries.prepare(queryId);
        for (int i = 0; i < query.parameters().size(); i++) {
            final String value = FILTER_VALUES.get(query.parameters().get(i).name());
            if (value != null) {
                query = queries.withInput(query, i, value);
            }
        }

        assertFalse(queries.run(query).columns().isEmpty(), queryId);
    }

    // ---------- particular queries ----------

    @Test
    void rangeParametersDefaultToTheDataAndSettingsToTheirFixedValue()
        throws Exception
    {
        final PreparedQuery bands = queries.prepare("Q10");
        assertEquals(
            List.of(
                new BigDecimal("3.0"),
                new BigDecimal("3.0"),
                LocalDate.of(2022, 12, 1),
                LocalDate.of(2023, 1, 10)
            ),
            bands.values().subList(0, 4)
        );
        assertEquals(ParameterType.INTEGER, queries.prepare("Q23").parameters().getFirst().type());
        assertEquals(5L, queries.prepare("Q23").values().getFirst());
    }

    @Test
    void groupsWithoutDataAreMarkedRatherThanDropped()
        throws Exception
    {
        final QueryResult neighbourhoods = queries.run(queries.prepare("Q04"));
        assertEquals(
            List.of("Central", "4", "2", "50.0", "52.5", "Has performance data"),
            neighbourhoods.rows().get(0)
        );
        assertEquals(
            List.of("Quiet", "0", "0", QueryResult.NULL, QueryResult.NULL, "No performance data"),
            neighbourhoods.rows().get(1)
        );
    }

    @Test
    void passUpsWithoutANeighbourhoodAreCountedAsUnassigned()
        throws Exception
    {
        final QueryResult passUps = queries.run(queries.prepare("Q11"));

        assertEquals(
            List.of(List.of("Central", "1"), List.of("Quiet", "1"), List.of("Unassigned", "0")),
            passUps.rows()
        );
    }

    @Test
    void semestersSplitTheAcademicYear()
        throws Exception
    {
        final QueryResult result = queries.run(queries.prepare("Q12"));

        assertEquals(
            List.of(
                "AcademicYearStart", "Semester", "TotalObservations", "LateObservations",
                "LatePercentage", "AvgAbsDeviation", "AvgLateness"
            ),
            result.columns()
        );
        assertEquals(List.of("2022", "Fall", "2", "1", "50.0", "75.0", "120.0"), result.rows().get(0));
        assertEquals(List.of("2022", "Winter", "2", "1", "50.0", "30.0", "60.0"), result.rows().get(1));
    }

    // ---------- filters ----------

    @Test
    void aFilterNarrowsTheRows()
        throws Exception
    {
        final PreparedQuery stops = queries.prepare("Q07");
        assertEquals(2, queries.run(stops).rows().size());

        final QueryResult central = queries.run(queries.withInput(stops, STOPS_NEIGHBORHOOD, "Central"));
        assertEquals(1, central.rows().size());
        assertEquals("10001", central.rows().getFirst().get(2));
    }

    @Test
    void textNotInTheDataIsRefused()
        throws Exception
    {
        final PreparedQuery stops = queries.prepare("Q07");
        final PreparedQuery weather = queries.prepare("Q08");

        assertThrows(
            ValueNotInDataException.class,
            () -> queries.withInput(stops, STOPS_ROUTE_NUMBER, "99")
        );
        assertThrows(
            ValueNotInDataException.class,
            () -> queries.withInput(weather, WEATHER_CATEGORY, "peak")
        );
        assertEquals(
            "Peak",
            queries.withInput(weather, WEATHER_CATEGORY, "Peak").values().get(WEATHER_CATEGORY)
        );
    }

    @Test
    void theValuesATextFilterMayTakeAreListed()
        throws Exception
    {
        final PreparedQuery weather = queries.prepare("Q08");

        assertEquals(
            List.of("Off-Peak", "Peak"),
            queries.knownValues(weather.parameters().get(WEATHER_CATEGORY), KNOWN_VALUES_LIMIT)
        );
    }

    @Test
    void datesOutsideTheDataAreRefused()
        throws Exception
    {
        final PreparedQuery weather = queries.prepare("Q08");

        final PreparedQuery early = queries.withInput(weather, WEATHER_START_DATE, "2010-01-01");
        assertThrows(
            EndDateBeforeDataException.class,
            () -> queries.withInput(early, WEATHER_END_DATE, "2011-01-01")
        );

        final PreparedQuery anyEnd = weather.withValue(WEATHER_END_DATE, null);
        assertThrows(
            StartDateAfterDataException.class,
            () -> queries.withInput(anyEnd, WEATHER_START_DATE, "2030-01-01")
        );
    }

    @Test
    void aDateRangeStartsAtTheFirstDateInTheData()
        throws Exception
    {
        final PreparedQuery weather = queries.prepare("Q08");

        assertEquals(
            queries.dataEnd(weather.parameters().get(WEATHER_START_DATE), false),
            weather.values().get(WEATHER_START_DATE)
        );
    }
}
