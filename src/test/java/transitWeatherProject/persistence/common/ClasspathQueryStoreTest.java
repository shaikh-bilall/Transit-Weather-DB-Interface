package transitWeatherProject.persistence.common;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import transitWeatherProject.logic.domain.ColumnRef;
import transitWeatherProject.logic.domain.ParameterType;
import transitWeatherProject.logic.domain.PreparedQuery;
import transitWeatherProject.logic.domain.QueryEntry;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks the queries every database shares, through a minimal store over an in-memory SQLite database.
 */
class ClasspathQueryStoreTest {

    private static final ColumnRef DATE = new ColumnRef("TimeAndWeather", "Date");
    private static final ColumnRef TIME = new ColumnRef("TimeAndWeather", "Time");
    private static final ColumnRef STOP = new ColumnRef("BusStop", "StopNumber");
    private static final ColumnRef LATITUDE = new ColumnRef("BusStop", "Latitude");
    private static final ColumnRef SEATS = new ColumnRef("BusStop", "Seats");

    Connection connection;
    ClasspathQueryStore store;

    // A store that quotes names and binds values in the simplest way SQLite accepts.
    private static final class StandInQueryStore extends ClasspathQueryStore {

        StandInQueryStore(
            final Connection connection
        ) {
            super(connection, "/sqlite/queries/");
        }

        @Override
        protected String quote(
            final String identifier
        ) {
            return '"' + identifier + '"';
        }

        @Override
        public void bind(
            final PreparedStatement statement,
            final int position,
            final ParameterType type,
            final Object value
        )
            throws SQLException
        {
            if (value == null) {
                statement.setNull(position, Types.NULL);
            } else {
                statement.setString(position, value.toString());
            }
        }
    }

    @BeforeEach
    void setUp()
        throws Exception
    {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        try (Statement st = connection.createStatement()) {
            st.execute("CREATE TABLE TimeAndWeather (Date TEXT, Time TEXT)");
            st.execute("CREATE TABLE BusStop (StopNumber TEXT, Latitude REAL, Seats INTEGER)");
        }
        store = new StandInQueryStore(connection);
    }

    @AfterEach
    void tearDown()
        throws Exception
    {
        connection.close();
    }

    // Inserts three hours of weather and three stops.
    private void insertRows()
        throws Exception
    {
        try (Statement st = connection.createStatement()) {
            st.execute(
                "INSERT INTO TimeAndWeather VALUES ('2023-09-02', '08:00:00'),"
                + " ('2023-09-01', '07:00:00'), ('2023-09-03', '09:00:00')"
            );
            st.execute(
                "INSERT INTO BusStop VALUES ('10002', 49.91, 3), ('10001', 49.87, 2),"
                + " ('10003', 49.95, 1), ('10001', 49.87, 2)"
            );
        }
    }

    // ---------- menus ----------

    @Test
    void listsEachMenusQueriesWithTheirTitles()
        throws Exception
    {
        final List<QueryEntry> expected = new ArrayList<>();
        for (String id : QueryDefinitions.ids(QueryDefinitions.PREDEFINED)) {
            expected.add(new QueryEntry(id, QueryDefinitions.read(id).title()));
        }

        assertEquals(expected, store.predefinedQueries());
    }

    @Test
    void listsTheBrowseQueriesInMenuOrder()
        throws Exception
    {
        assertEquals(
            QueryDefinitions.ids(QueryDefinitions.BROWSE),
            store.browseQueries().stream().map(QueryEntry::id).toList()
        );
    }

    // ---------- preparing a query ----------

    @Test
    void preparesAQueryWithItsSpec()
        throws Exception
    {
        final PreparedQuery query = store.query("TestWeather");
        final QueryDefinition definition = QueryDefinitions.read("TestWeather");

        assertEquals("TestWeather", query.id());
        assertEquals(definition.title(), query.title());
        assertEquals(definition.description(), query.description());
        assertEquals(definition.parameters(), query.parameters());
    }

    @Test
    void preparesAQueryWithItsDefaultValues()
        throws Exception
    {
        insertRows();

        final PreparedQuery query = store.query("TestWeather");

        assertEquals(
            List.of(LocalDate.of(2023, 9, 1), LocalDate.of(2023, 9, 3), LocalTime.of(7, 0)),
            query.values().subList(0, 3)
        );
        assertNull(query.values().get(3));
    }

    @Test
    void aDefaultFromAnEmptyColumnHasNoValue()
        throws Exception
    {
        final PreparedQuery query = store.query("TestWeather");

        assertNull(query.values().get(0));
        assertNull(query.values().get(1));
    }

    // ---------- the data ----------

    // name, column, maximum, type, expected value
    static Stream<Arguments> columnEnds() {
        return Stream.of(
            Arguments.of("first date", DATE, false, ParameterType.DATE, LocalDate.of(2023, 9, 1)),
            Arguments.of("last date", DATE, true, ParameterType.DATE, LocalDate.of(2023, 9, 3)),
            Arguments.of("first time", TIME, false, ParameterType.TIME, LocalTime.of(7, 0)),
            Arguments.of("last time", TIME, true, ParameterType.TIME, LocalTime.of(9, 0)),
            Arguments.of("smallest whole number", SEATS, false, ParameterType.INTEGER, 1L),
            Arguments.of("largest decimal number",
                LATITUDE, true, ParameterType.DECIMAL, new BigDecimal("49.95")),
            Arguments.of("first text", STOP, false, ParameterType.TEXT, "10001")
        );
    }

    @ParameterizedTest(name = "finds the {0}")
    @MethodSource("columnEnds")
    void findsAColumnsSmallestOrLargestValue(
        final String name,
        final ColumnRef column,
        final boolean maximum,
        final ParameterType type,
        final Object expected
    )
        throws Exception
    {
        insertRows();

        assertEquals(expected, store.columnEnd(column, maximum, type));
    }

    @Test
    void anEmptyColumnHasNoSmallestOrLargestValue()
        throws Exception
    {
        assertNull(store.columnEnd(DATE, false, ParameterType.DATE));
        assertNull(store.columnEnd(DATE, true, ParameterType.DATE));
    }

    @Test
    void tellsWhetherSomeRowHasAValue()
        throws Exception
    {
        insertRows();

        assertTrue(store.contains(STOP, ParameterType.TEXT, "10002"));
        assertFalse(store.contains(STOP, ParameterType.TEXT, "99999"));
    }

    @Test
    void listsAColumnsDifferentValuesInOrder()
        throws Exception
    {
        insertRows();

        assertEquals(List.of("10001", "10002", "10003"), store.distinctValues(STOP, 10));
    }

    @Test
    void listsAtMostTheAskedNumberOfValues()
        throws Exception
    {
        insertRows();

        assertEquals(List.of("10001", "10002"), store.distinctValues(STOP, 2));
    }
}
