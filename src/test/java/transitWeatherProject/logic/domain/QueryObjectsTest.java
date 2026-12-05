package transitWeatherProject.logic.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Checks the domain objects a query is made of.
 */
class QueryObjectsTest {

    private static final ParameterSpec START_DATE =
        new ParameterSpec("StartDate", "First date", ParameterType.DATE);
    private static final ParameterSpec ROUTE = new ParameterSpec("Route", "Route number", ParameterType.TEXT);

    // A query with a start date and a route, both set.
    private static PreparedQuery query() {
        return new PreparedQuery(
            "Q",
            "Title",
            "Description",
            "SELECT 1",
            List.of(START_DATE, ROUTE),
            List.of(LocalDate.of(2023, 9, 1), "11"),
            List.of(0, 1, PreparedQuery.ROW_LIMIT)
        );
    }

    // ---------- columns and parameters ----------

    @Test
    void aColumnIsWrittenTableDotColumn() {
        assertEquals("BusStop.StopNumber", new ColumnRef("BusStop", "StopNumber").toString());
    }

    @Test
    void aParameterWithoutAColumnHasNoKnownValues() {
        final ParameterSpec cutoff = new ParameterSpec(
            "Cutoff",
            "Cutoff",
            ParameterType.DECIMAL,
            Optional.of(BigDecimal.ZERO),
            Optional.of(BigDecimal.TEN)
        );

        assertEquals(Optional.of(BigDecimal.ZERO), cutoff.minimum());
        assertEquals(Optional.of(BigDecimal.TEN), cutoff.maximum());
        assertEquals(Optional.empty(), cutoff.knownValues());
    }

    @Test
    void aParameterWithoutBoundsOrAColumnHasNeither() {
        assertEquals(Optional.empty(), ROUTE.minimum());
        assertEquals(Optional.empty(), ROUTE.maximum());
        assertEquals(Optional.empty(), ROUTE.knownValues());
    }

    // ---------- prepared queries ----------

    @Test
    void changingAValueGivesANewQueryWithOnlyThatValueChanged() {
        final PreparedQuery original = query();

        final PreparedQuery changed = original.withValue(1, "24");

        assertNotSame(original, changed);
        assertEquals(List.of(LocalDate.of(2023, 9, 1), "24"), changed.values());
        assertEquals(original.sql(), changed.sql());
        assertEquals(original.parameters(), changed.parameters());
        assertEquals(original.bindingOrder(), changed.bindingOrder());
    }

    @Test
    void changingAValueLeavesTheOriginalQueryAsItWas() {
        final PreparedQuery original = query();

        original.withValue(1, "24");

        assertEquals(List.of(LocalDate.of(2023, 9, 1), "11"), original.values());
    }

    // ---------- results ----------

    @Test
    void aResultKeepsItsOwnCopyOfTheColumnsAndRows() {
        final List<String> columns = new ArrayList<>(List.of("A", "B"));
        final List<String> row = new ArrayList<>(List.of("1", "2"));
        final List<List<String>> rows = new ArrayList<>(List.of(row));

        final QueryResult result = new QueryResult(columns, rows, false);
        columns.add("C");
        row.set(0, "changed");
        rows.add(List.of("3", "4"));

        assertEquals(List.of("A", "B"), result.columns());
        assertEquals(List.of(List.of("1", "2")), result.rows());
    }

    @Test
    void aResultDoesNotAllowModifications() {
        final QueryResult result = new QueryResult(List.of("A"), List.of(List.of("1")), true);

        assertThrows(
            UnsupportedOperationException.class,
            () -> result.columns().add("B")
        );
        assertThrows(
            UnsupportedOperationException.class,
            () -> result.rows().add(List.of("2"))
        );
        assertThrows(
            UnsupportedOperationException.class,
            () -> result.rows().getFirst().set(0, "changed")
        );
    }
}
