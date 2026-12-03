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

/**
 * Uses the test-only query specs and SQL under the test resources.
 */
class SqliteQueryStoreTest {

    @TempDir
    Path dir;
    SqliteDatabase database;

    @BeforeEach
    void setUp()
        throws Exception
    {
        database = SqliteDatabase.open(dir.resolve("test.db"));
        database.schema().recreateTables();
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
                "INSERT INTO TimeAndWeather (Date, Time, Temperature, SnowOnGround, WindChill, Precipitation)"
                + " VALUES ('2023-09-01', '07:00:00', 10.5, 0.0, 10.5, 0.0),"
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
        final PreparedQuery query = database.queries().query("TestStops");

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
        assertEquals(List.of(0, 0, 1, PreparedQuery.ROW_LIMIT), query.bindingOrder());
        assertTrue(query.sql().contains("(? IS NULL OR NeighborhoodName = ?)"), query.sql());
        assertTrue(query.sql().contains("'Closed: :Neighborhood'"), query.sql());
    }

    @Test
    void rangeDefaultsAreTheDataEndsAndExactMatchDefaultsAreNull()
        throws Exception
    {
        insertFixture();

        final PreparedQuery stops = database.queries().query("TestStops");
        assertNull(stops.values().get(0));
        assertEquals(new BigDecimal("49.87"), stops.values().get(1));

        final PreparedQuery weather = database.queries().query("TestWeather");
        assertEquals(LocalDate.of(2023, 9, 1), weather.values().get(0));
        assertEquals(LocalDate.of(2023, 9, 2), weather.values().get(1));
        assertEquals(LocalTime.of(7, 0), weather.values().get(2));
        assertNull(weather.values().get(3));
    }

    @Test
    void defaultsFollowTheDataEachTimeAQueryIsPrepared()
        throws Exception
    {
        assertNull(database.queries().query("TestWeather").values().get(0));
        insertFixture();
        assertEquals(LocalDate.of(2023, 9, 1), database.queries().query("TestWeather").values().get(0));
    }

    // ---------- binding ----------

    @Test
    void boundValuesFilterLikeTheStoredText()
        throws Exception
    {
        insertFixture();

        final PreparedQuery stops = database.queries().query("TestStops");
        assertEquals(List.of(List.of("00100", "Main"), List.of("10001", "Osborne")), run(stops, 10));
        assertEquals(List.of(List.of("00100", "Main")), run(stops.withValue(0, "Central"), 10));
        assertEquals(List.of(List.of("00100", "Main")), run(stops, 1));

        final PreparedQuery weather = database.queries().query("TestWeather");
        assertEquals(
            List.of(List.of("2023-09-02", "08:00:00")),
            run(weather.withValue(2, LocalTime.of(7, 30)), 10)
        );
        assertEquals(
            List.of(List.of("2023-09-01", "07:00:00")),
            run(weather.withValue(1, LocalDate.of(2023, 9, 1)).withValue(3, 5L), 10)
        );
    }
}
