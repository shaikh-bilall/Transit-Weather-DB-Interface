package transitWeatherProject.persistence.sqlite;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import transitWeatherProject.logic.domain.ParameterSpec;
import transitWeatherProject.logic.domain.ParameterType;
import transitWeatherProject.logic.domain.PreparedQuery;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static transitWeatherProject.TestUtils.INSERT_WEATHER;
import static transitWeatherProject.TestUtils.openDatabaseWithTables;

/**
 * Uses the test-only query specs and SQL under the test resources.
 */
class SqliteQueryStoreTest {

    private static final long ENOUGH_ROWS = 10;
    private static final long ONE_ROW = 1;

    private static final String STOPS = "TestStops";
    private static final String WEATHER = "TestWeather";
    private static final int STOPS_NEIGHBORHOOD = 0;
    private static final int STOPS_MIN_LATITUDE = 1;
    private static final int WEATHER_DATE_FROM = 0;
    private static final int WEATHER_DATE_TO = 1;
    private static final int WEATHER_FROM = 2;
    private static final int WEATHER_MAX_HOURS = 3;

    @TempDir
    Path dir;
    SqliteDatabase database;

    @BeforeEach
    void setUp()
        throws Exception
    {
        database = openDatabaseWithTables(dir);
    }

    @AfterEach
    void tearDown()
        throws Exception
    {
        database.close();
    }

    // Inserts two neighbourhoods, two stops and two hours of weather.
    private void insertFixture()
        throws Exception
    {
        try (Statement st = database.connection().createStatement()) {
            st.execute("INSERT INTO Neighborhood VALUES ('Central', 1, 'POLYGON EMPTY')");
            st.execute("INSERT INTO Neighborhood VALUES ('North', 2, 'POLYGON EMPTY')");
            st.execute("INSERT INTO BusStop VALUES ('00100', 'Main', 49.9, -97.1, 'Central')");
            st.execute("INSERT INTO BusStop VALUES ('10001', 'Osborne', 49.87, -97.14, 'North')");
            st.execute(
                INSERT_WEATHER
                + "('2023-09-01', '07:00:00', 10.5, 0.0, 10.5, 0.0),"
                + " ('2023-09-02', '08:00:00', 11.0, 0.0, 11.0, 0.0)"
            );
        }
    }

    // Runs a query with the given row limit and returns the first two columns of each row.
    private List<List<String>> run(
        final PreparedQuery query,
        final long limit
    )
        throws Exception
    {
        final List<List<String>> rows = new ArrayList<>();
        try (PreparedStatement st = database.connection().prepareStatement(query.sql())) {
            for (int position = 1; position <= query.bindingOrder().size(); position++) {
                final int parameter = query.bindingOrder().get(position - 1);
                if (parameter == PreparedQuery.ROW_LIMIT) {
                    database.queries().bind(st, position, ParameterType.INTEGER, limit);
                } else {
                    database.queries().bind(
                        st,
                        position,
                        query.parameters().get(parameter).type(),
                        query.values().get(parameter)
                    );
                }
            }
            try (ResultSet rs = st.executeQuery()) {
                while (rs.next()) {
                    rows.add(List.of(rs.getString(1), String.valueOf(rs.getString(2))));
                }
            }
        }
        return rows;
    }

    // ---------- preparing a query ----------

    @Test
    void readsTheSharedSpecAndThisDatabasesSql()
        throws Exception
    {
        final PreparedQuery query = database.queries().query(STOPS);

        assertEquals("Stops in a neighbourhood", query.title());
        assertEquals(
            List.of(
                new ParameterSpec("Neighborhood", "Neighbourhood", ParameterType.TEXT),
                new ParameterSpec(
                    "MinLatitude",
                    "Lowest latitude",
                    ParameterType.DECIMAL,
                    Optional.of(new BigDecimal("-90")),
                    Optional.of(new BigDecimal("90"))
                )
            ),
            query.parameters()
        );
        assertEquals(
            List.of(STOPS_NEIGHBORHOOD, STOPS_NEIGHBORHOOD, STOPS_MIN_LATITUDE, PreparedQuery.ROW_LIMIT),
            query.bindingOrder()
        );
        assertTrue(query.sql().contains("(? IS NULL OR NeighborhoodName = ?)"), query.sql());
        assertTrue(query.sql().contains("'Closed: :Neighborhood'"), query.sql());
    }

    @Test
    void exactMatchDefaultsAreNullAndRangeDefaultsAreTheDataEnds()
        throws Exception
    {
        insertFixture();

        final PreparedQuery stops = database.queries().query(STOPS);
        assertNull(stops.values().get(STOPS_NEIGHBORHOOD));
        assertEquals(new BigDecimal("49.87"), stops.values().get(STOPS_MIN_LATITUDE));

        final PreparedQuery weather = database.queries().query(WEATHER);
        assertEquals(LocalDate.of(2023, 9, 1), weather.values().get(WEATHER_DATE_FROM));
        assertEquals(LocalDate.of(2023, 9, 2), weather.values().get(WEATHER_DATE_TO));
        assertEquals(LocalTime.of(7, 0), weather.values().get(WEATHER_FROM));
        assertNull(weather.values().get(WEATHER_MAX_HOURS));
    }

    @Test
    void defaultsFollowTheDataEachTimeAQueryIsPrepared()
        throws Exception
    {
        assertNull(database.queries().query(WEATHER).values().get(WEATHER_DATE_FROM));
        insertFixture();
        assertEquals(
            LocalDate.of(2023, 9, 1),
            database.queries().query(WEATHER).values().get(WEATHER_DATE_FROM)
        );
    }

    // ---------- binding ----------

    @Test
    void boundTextFiltersLikeTheStoredText()
        throws Exception
    {
        insertFixture();
        final PreparedQuery stops = database.queries().query(STOPS);

        assertEquals(
            List.of(List.of("00100", "Main"), List.of("10001", "Osborne")),
            run(stops, ENOUGH_ROWS)
        );
        assertEquals(
            List.of(List.of("00100", "Main")),
            run(stops.withValue(STOPS_NEIGHBORHOOD, "Central"), ENOUGH_ROWS)
        );
    }

    @Test
    void theBoundRowLimitCutsTheResult()
        throws Exception
    {
        insertFixture();

        assertEquals(
            List.of(List.of("00100", "Main")),
            run(database.queries().query(STOPS), ONE_ROW)
        );
    }

    @Test
    void boundDatesTimesAndNumbersFilterLikeTheStoredText()
        throws Exception
    {
        insertFixture();
        final PreparedQuery weather = database.queries().query(WEATHER);

        assertEquals(
            List.of(List.of("2023-09-02", "08:00:00")),
            run(weather.withValue(WEATHER_FROM, LocalTime.of(7, 30)), ENOUGH_ROWS)
        );
        assertEquals(
            List.of(List.of("2023-09-01", "07:00:00")),
            run(
                weather.withValue(WEATHER_DATE_TO, LocalDate.of(2023, 9, 1)).withValue(WEATHER_MAX_HOURS, 5L),
                ENOUGH_ROWS
            )
        );
    }
}
