package transitWeatherProject.logic.domain;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks the domain objects that describe the database's tables.
 */
class SchemaObjectsTest {

    private static final TableSchema STOPS = new TableSchema(
        "BusStop",
        new TableColumns(
            List.of("StopNumber", "StopName", "NeighborhoodName"),
            Set.of("StopNumber", "NeighborhoodName"),
            List.of("StopNumber")
        ),
        List.of()
    );

    // ---------- tables ----------

    @Test
    void aTableKeepsItsNameColumnsAndKeys() {
        assertEquals("BusStop", STOPS.name);
        assertEquals(List.of("StopNumber", "StopName", "NeighborhoodName"), STOPS.columns);
        assertEquals(Set.of("StopNumber", "NeighborhoodName"), STOPS.required);
        assertEquals(List.of("StopNumber"), STOPS.primaryKey);
    }

    @Test
    void aTableReferencesEachParentOfItsForeignKeys() {
        final TableSchema performance = new TableSchema(
            "Performance",
            new TableColumns(
                List.of("RouteNumber", "RouteDestination", "StopNumber", "Date", "Time"),
                Set.of("RouteNumber", "RouteDestination", "StopNumber", "Date", "Time"),
                List.of("RouteNumber", "RouteDestination", "StopNumber", "Date", "Time")
            ),
            List.of(
                new ForeignKey(
                    "StoppedAt",
                    List.of("RouteNumber", "RouteDestination", "StopNumber"),
                    List.of()
                ),
                new ForeignKey("BusStop", List.of("StopNumber"), List.of()),
                new ForeignKey("TimeAndWeather", List.of("Date", "Time"), List.of())
            )
        );

        assertEquals(Set.of("StoppedAt", "BusStop", "TimeAndWeather"), performance.references);
        assertEquals(3, performance.foreignKeys.size());
    }

    @Test
    void aTableWithoutForeignKeysReferencesNothing() {
        assertTrue(STOPS.references.isEmpty());
        assertTrue(STOPS.foreignKeys.isEmpty());
    }

    // ---------- foreign keys ----------

    @Test
    void aForeignKeyReferencesTheParentColumnsItNames() {
        final ForeignKey key = new ForeignKey("BusStop", List.of("Stop"), List.of("StopNumber"));

        assertEquals(List.of("StopNumber"), key.referencedColumns(STOPS));
    }

    @Test
    void aForeignKeyThatNamesNoColumnsReferencesTheParentsPrimaryKey() {
        final ForeignKey key = new ForeignKey("BusStop", List.of("StopNumber"), List.of());

        assertEquals(STOPS.primaryKey, key.referencedColumns(STOPS));
    }
}
