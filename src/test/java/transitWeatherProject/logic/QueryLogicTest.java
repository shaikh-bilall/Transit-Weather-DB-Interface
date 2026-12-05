package transitWeatherProject.logic;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import transitWeatherProject.logic.domain.ColumnRef;
import transitWeatherProject.logic.domain.ParameterSpec;
import transitWeatherProject.logic.domain.ParameterType;
import transitWeatherProject.logic.domain.PreparedQuery;
import transitWeatherProject.logic.domain.QueryResult;
import transitWeatherProject.logic.exceptions.EndDateBeforeStartDateException;
import transitWeatherProject.logic.exceptions.StartDateAfterEndDateException;
import transitWeatherProject.logic.exceptions.ValueAboveMaximumException;
import transitWeatherProject.logic.exceptions.ValueBelowMinimumException;
import transitWeatherProject.logic.exceptions.ValueNotADateException;
import transitWeatherProject.logic.exceptions.ValueNotADecimalNumberException;
import transitWeatherProject.logic.exceptions.ValueNotATimeException;
import transitWeatherProject.logic.exceptions.ValueNotAWholeNumberException;
import transitWeatherProject.persistence.sqlite.SqliteDatabase;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static transitWeatherProject.TestUtils.INSERT_WEATHER;
import static transitWeatherProject.TestUtils.openDatabaseWithTables;

/**
 * Runs the test-only queries under the test resources against a small SQLite database.
 */
class QueryLogicTest {

    private static final int ROW_LIMIT = 2;
    private static final String WEATHER = "TestWeather";
    private static final String STOPS = "TestStops";
    private static final int WEATHER_DATE_TO = 1;
    private static final int WEATHER_FROM = 2;
    private static final int WEATHER_MAX_HOURS = 3;
    private static final int STOPS_NEIGHBORHOOD = 0;
    private static final int STOPS_MIN_LATITUDE = 1;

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
                + "('2023-09-01', '07:00:00', 10.5, 0.0, 10.5, 0.0),"
                + " ('2023-09-01', '08:00:00', 11.0, 0.0, 11.0, 0.0),"
                + " ('2023-09-02', '09:00:00', 12.0, 1.5, 12.0, 0.0)"
            );
            st.execute("INSERT INTO Neighborhood VALUES ('Central', 1, 'POLYGON EMPTY')");
            st.execute("INSERT INTO BusStop VALUES ('00100', 'Main', 49.9, -97.1, 'Central')");
        }
        queries = new TransitWeatherQueryLogic(ROW_LIMIT);
    }

    @AfterEach
    void tearDown()
        throws Exception
    {
        database.close();
    }

    // A date parameter whose values come from a table's Date column.
    private static ParameterSpec dateParameter(
        final String table
    ) {
        return new ParameterSpec(
            "StartDate",
            "First date",
            ParameterType.DATE,
            Optional.empty(),
            Optional.empty(),
            Optional.of(new ColumnRef(table, "Date"))
        );
    }

    // ---------- results ----------

    @Test
    void showsTheFirstRowsAndSaysWhenThereAreMore()
        throws Exception
    {
        final QueryResult result = queries.run(queries.prepare(WEATHER));

        assertEquals(
            List.of("Date", "Time", "Temperature", "SnowOnGround", "Category"),
            result.columns()
        );
        assertEquals(ROW_LIMIT, result.rows().size());
        assertTrue(result.moreRows());
        assertEquals(
            List.of("2023-09-01", "07:00:00", "10.5", "0.0", "Off-Peak"),
            result.rows().get(0)
        );
    }

    @Test
    void saysNothingMoreWhenEveryRowIsShown()
        throws Exception
    {
        final QueryResult exact = queries.run(
            queries.withInput(queries.prepare(WEATHER), WEATHER_FROM, "08:00")
        );

        assertEquals(ROW_LIMIT, exact.rows().size());
        assertFalse(exact.moreRows());
    }

    @Test
    void aSqlNullIsShownAsNull()
        throws Exception
    {
        try (Statement st = database.connection().createStatement()) {
            st.execute("UPDATE TimeAndWeather SET Category = NULL WHERE Time = '07:00:00'");
        }
        final PreparedQuery query = queries.withInput(
            queries.prepare(WEATHER),
            WEATHER_DATE_TO,
            "2023-09-01"
        );
        final QueryResult result = queries.run(queries.withInput(query, WEATHER_FROM, "07:00:00"));

        assertEquals(QueryResult.NULL, result.rows().get(0).get(4));
        assertEquals("Peak", result.rows().get(1).get(4));
    }

    // ---------- input ----------

    // name, query, parameter, input, expected value
    static Stream<Arguments> typedInputs() {
        return Stream.of(
            Arguments.of("date with surrounding spaces",
                WEATHER, WEATHER_DATE_TO, " 2023-09-01 ", LocalDate.of(2023, 9, 1)),
            Arguments.of("time",
                WEATHER, WEATHER_FROM, "08:30:00", LocalTime.of(8, 30)),
            Arguments.of("whole number",
                WEATHER, WEATHER_MAX_HOURS, "12", 12L),
            Arguments.of("decimal number",
                STOPS, STOPS_MIN_LATITUDE, "49.5", new BigDecimal("49.5")),
            Arguments.of("text",
                STOPS, STOPS_NEIGHBORHOOD, "Central", "Central")
        );
    }

    @ParameterizedTest(name = "typed: {0}")
    @MethodSource("typedInputs")
    void inputIsTypedBeforeItIsBound(
        final String name,
        final String queryId,
        final int parameter,
        final String input,
        final Object expected
    )
        throws Exception
    {
        assertEquals(
            expected,
            queries.withInput(queries.prepare(queryId), parameter, input).values().get(parameter)
        );
    }

    @Test
    void blankTextTurnsAFilterOff()
        throws Exception
    {
        final PreparedQuery central = queries.withInput(
            queries.prepare(STOPS),
            STOPS_NEIGHBORHOOD,
            "Central"
        );

        assertNull(queries.withInput(central, STOPS_NEIGHBORHOOD, "  ").values().get(STOPS_NEIGHBORHOOD));
    }

    @Test
    void aTextFilterMatchesExactly()
        throws Exception
    {
        final PreparedQuery stops = queries.prepare(STOPS);

        assertEquals(
            1,
            queries.run(queries.withInput(stops, STOPS_NEIGHBORHOOD, "Central")).rows().size()
        );
        assertEquals(
            0,
            queries.run(queries.withInput(stops, STOPS_NEIGHBORHOOD, "North")).rows().size()
        );
    }

    // name, query, parameter, input, expected exception
    static Stream<Arguments> invalidInputs() {
        return Stream.of(
            Arguments.of("impossible date",
                WEATHER, WEATHER_DATE_TO, "2023-02-30", ValueNotADateException.class),
            Arguments.of("SQL as a date",
                WEATHER, WEATHER_DATE_TO, "'; DROP", ValueNotADateException.class),
            Arguments.of("impossible time",
                WEATHER, WEATHER_FROM, "25:00", ValueNotATimeException.class),
            Arguments.of("decimal as a whole number",
                WEATHER, WEATHER_MAX_HOURS, "1.5", ValueNotAWholeNumberException.class),
            Arguments.of("whole number below its minimum",
                WEATHER, WEATHER_MAX_HOURS, "0", ValueBelowMinimumException.class),
            Arguments.of("whole number above its maximum",
                WEATHER, WEATHER_MAX_HOURS, "25", ValueAboveMaximumException.class),
            Arguments.of("text as a decimal number",
                STOPS, STOPS_MIN_LATITUDE, "north", ValueNotADecimalNumberException.class),
            Arguments.of("decimal number above its maximum",
                STOPS, STOPS_MIN_LATITUDE, "90.1", ValueAboveMaximumException.class)
        );
    }

    @ParameterizedTest(name = "rejects: {0}")
    @MethodSource("invalidInputs")
    void invalidInputIsRejectedBeforeItReachesTheDatabase(
        final String name,
        final String queryId,
        final int parameter,
        final String input,
        final Class<? extends Exception> expected
    )
        throws Exception
    {
        final PreparedQuery query = queries.prepare(queryId);

        assertThrows(
            expected,
            () -> queries.withInput(query, parameter, input)
        );
    }

    @Test
    void theDateRangeCannotRunBackwards()
        throws Exception
    {
        final PreparedQuery range = new PreparedQuery(
            "Range",
            "Range",
            "",
            "SELECT 1",
            List.of(
                new ParameterSpec("StartDate", "First date", ParameterType.DATE),
                new ParameterSpec("EndDate", "Last date", ParameterType.DATE)
            ),
            List.of(LocalDate.of(2022, 9, 1), LocalDate.of(2024, 8, 31)),
            List.of(PreparedQuery.ROW_LIMIT)
        );
        final PreparedQuery start = queries.withInput(range, 0, "2023-01-31");

        assertThrows(
            EndDateBeforeStartDateException.class,
            () -> queries.withInput(start, 1, "2022-01-31")
        );
        assertEquals(LocalDate.of(2023, 1, 31), queries.withInput(start, 1, "2023-01-31").values().get(1));
        assertThrows(
            StartDateAfterEndDateException.class,
            () -> queries.withInput(range, 0, "2024-09-01")
        );

        final PreparedQuery anyEnd = range.withValue(1, null);
        assertEquals(LocalDate.of(2030, 1, 1), queries.withInput(anyEnd, 0, "2030-01-01").values().get(0));
    }

    // ---------- the data ----------

    @Test
    void listsAtMostTheAskedNumberOfKnownValuesInOrder()
        throws Exception
    {
        final ParameterSpec time = new ParameterSpec(
            "Time",
            "Time",
            ParameterType.TEXT,
            Optional.empty(),
            Optional.empty(),
            Optional.of(new ColumnRef("TimeAndWeather", "Time"))
        );

        assertEquals(List.of("07:00:00", "08:00:00"), queries.knownValues(time, 2));
    }

    @Test
    void findsTheFirstAndLastDateInTheData()
        throws Exception
    {
        final ParameterSpec date = dateParameter("TimeAndWeather");

        assertEquals(LocalDate.of(2023, 9, 1), queries.dataEnd(date, false));
        assertEquals(LocalDate.of(2023, 9, 2), queries.dataEnd(date, true));
    }

    @Test
    void dataWithoutDatesHasNoFirstOrLastDate()
        throws Exception
    {
        final ParameterSpec date = dateParameter("PassUp");

        assertNull(queries.dataEnd(date, false));
        assertNull(queries.dataEnd(date, true));
    }

    @Test
    void textIsBoundNotWrittenIntoTheSql()
        throws Exception
    {
        final PreparedQuery stops = queries.withInput(
            queries.prepare(STOPS),
            STOPS_NEIGHBORHOOD,
            "Central' OR '1'='1"
        );

        assertEquals(0, queries.run(stops).rows().size());
        assertEquals(1, queries.run(queries.prepare(STOPS)).rows().size());
    }
}
