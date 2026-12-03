package transitWeatherProject.logic;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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
import transitWeatherProject.persistence.Persistence;
import transitWeatherProject.persistence.sqlite.SqliteDatabase;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Runs the test-only queries under the test resources against a small SQLite database.
 */
class QueryLogicTest {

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
        database = SqliteDatabase.open(dir.resolve("test.db"));
        Persistence.use(database);
        database.schema().recreateTables();
        try (Statement st = database.connection().createStatement()) {
            st.execute(
                "INSERT INTO TimeAndWeather (Date, Time, Temperature, SnowOnGround, WindChill, Precipitation)"
                + " VALUES ('2023-09-01', '07:00:00', 10.5, 0.0, 10.5, 0.0),"
                + " ('2023-09-01', '08:00:00', 11.0, 0.0, 11.0, 0.0),"
                + " ('2023-09-02', '09:00:00', 12.0, 1.5, 12.0, 0.0)"
            );
            st.execute("INSERT INTO Neighborhood VALUES ('Central', 1, 'POLYGON EMPTY')");
            st.execute("INSERT INTO BusStop VALUES ('00100', 'Main', 49.9, -97.1, 'Central')");
        }
        queries = new TransitWeatherQueryLogic(2);
    }

    @AfterEach
    void tearDown()
        throws Exception
    {
        database.close();
    }

    // ---------- results ----------

    @Test
    void showsTheFirstRowsAndSaysWhenThereAreMore()
        throws Exception
    {
        final QueryResult result = queries.run(queries.prepare("TestWeather"));
        assertEquals(
            List.of("Date", "Time", "Temperature", "SnowOnGround", "Category"),
            result.columns()
        );
        assertEquals(2, result.rows().size());
        assertTrue(result.moreRows());
        assertEquals(
            List.of("2023-09-01", "07:00:00", "10.5", "0.0", "Off-Peak"),
            result.rows().get(0)
        );

        final QueryResult exact = queries.run(
            queries.withInput(queries.prepare("TestWeather"), WEATHER_FROM, "08:00")
        );
        assertEquals(2, exact.rows().size());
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
            queries.prepare("TestWeather"),
            WEATHER_DATE_TO,
            "2023-09-01"
        );
        final QueryResult result = queries.run(queries.withInput(query, WEATHER_FROM, "07:00:00"));

        assertEquals(QueryResult.NULL, result.rows().get(0).get(4));
        assertEquals("Peak", result.rows().get(1).get(4));
    }

    // ---------- input ----------

    @Test
    void inputIsTypedBeforeItIsBound()
        throws Exception
    {
        final PreparedQuery weather = queries.prepare("TestWeather");
        assertEquals(
            LocalDate.of(2023, 9, 1),
            queries.withInput(weather, WEATHER_DATE_TO, " 2023-09-01 ").values().get(WEATHER_DATE_TO)
        );
        assertEquals(
            LocalTime.of(8, 30),
            queries.withInput(weather, WEATHER_FROM, "08:30:00").values().get(WEATHER_FROM)
        );
        assertEquals(
            12L,
            queries.withInput(weather, WEATHER_MAX_HOURS, "12").values().get(WEATHER_MAX_HOURS)
        );

        final PreparedQuery stops = queries.prepare("TestStops");
        assertEquals(
            new BigDecimal("49.5"),
            queries.withInput(stops, STOPS_MIN_LATITUDE, "49.5").values().get(STOPS_MIN_LATITUDE)
        );
        final PreparedQuery central = queries.withInput(stops, STOPS_NEIGHBORHOOD, "Central");
        assertEquals("Central", central.values().get(STOPS_NEIGHBORHOOD));
        assertNull(queries.withInput(central, STOPS_NEIGHBORHOOD, "  ").values().get(STOPS_NEIGHBORHOOD));
        assertEquals(1, queries.run(central).rows().size());
        assertEquals(
            0,
            queries.run(queries.withInput(stops, STOPS_NEIGHBORHOOD, "North")).rows().size()
        );
    }

    @Test
    void invalidInputIsRejectedBeforeItReachesTheDatabase()
        throws Exception
    {
        final PreparedQuery weather = queries.prepare("TestWeather");
        assertThrows(
            ValueNotADateException.class,
            () -> queries.withInput(weather, WEATHER_DATE_TO, "2023-02-30")
        );
        assertThrows(
            ValueNotADateException.class,
            () -> queries.withInput(weather, WEATHER_DATE_TO, "'; DROP")
        );
        assertThrows(
            ValueNotATimeException.class,
            () -> queries.withInput(weather, WEATHER_FROM, "25:00")
        );
        assertThrows(
            ValueNotAWholeNumberException.class,
            () -> queries.withInput(weather, WEATHER_MAX_HOURS, "1.5")
        );
        assertThrows(
            ValueBelowMinimumException.class,
            () -> queries.withInput(weather, WEATHER_MAX_HOURS, "0")
        );
        assertThrows(
            ValueAboveMaximumException.class,
            () -> queries.withInput(weather, WEATHER_MAX_HOURS, "25")
        );

        final PreparedQuery stops = queries.prepare("TestStops");
        assertThrows(
            ValueNotADecimalNumberException.class,
            () -> queries.withInput(stops, STOPS_MIN_LATITUDE, "north")
        );
        assertThrows(
            ValueAboveMaximumException.class,
            () -> queries.withInput(stops, STOPS_MIN_LATITUDE, "90.1")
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

    @Test
    void textIsBoundNotWrittenIntoTheSql()
        throws Exception
    {
        final PreparedQuery stops = queries.withInput(
            queries.prepare("TestStops"),
            STOPS_NEIGHBORHOOD,
            "Central' OR '1'='1"
        );

        assertEquals(0, queries.run(stops).rows().size());
        assertEquals(1, queries.run(queries.prepare("TestStops")).rows().size());
    }
}
