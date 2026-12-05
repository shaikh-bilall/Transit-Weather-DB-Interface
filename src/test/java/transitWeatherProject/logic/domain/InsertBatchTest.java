package transitWeatherProject.logic.domain;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Checks how rows are collected into batches, without saving them.
 */
class InsertBatchTest {

    private static final TableSchema ROUTES = new TableSchema(
        "BusRoute",
        new TableColumns(
            List.of("RouteNumber", "RouteDestination"),
            Set.of("RouteNumber", "RouteDestination"),
            List.of("RouteNumber", "RouteDestination")
        ),
        List.of()
    );
    private static final List<String> COLUMNS = List.of("RouteNumber", "RouteDestination");

    // ---------- building ----------

    @Test
    void aBatchHoldsTheRowsAndOriginsInTheOrderTheyWereAdded() {
        final InsertBatch batch = InsertBatch.builder(ROUTES, COLUMNS)
            .add(new Object[]{"11", "Downtown"}, "BusRoute.csv:2")
            .add(new Object[]{"11", "Polo Park"}, "BusRoute.csv:3")
            .build();

        assertSame(ROUTES, batch.table());
        assertEquals(COLUMNS, batch.columns());
        assertEquals(2, batch.size());
        assertArrayEquals(new Object[]{"11", "Downtown"}, batch.rows().get(0));
        assertArrayEquals(new Object[]{"11", "Polo Park"}, batch.rows().get(1));
        assertEquals(List.of("BusRoute.csv:2", "BusRoute.csv:3"), batch.origins());
    }

    @Test
    void theBuilderCountsTheRowsAddedSinceTheLastBuild() {
        final InsertBatch.Builder builder = InsertBatch.builder(ROUTES, COLUMNS);

        builder.add(new Object[]{"11", "Downtown"}, "BusRoute.csv:2");
        assertEquals(1, builder.size());

        builder.build();
        assertEquals(0, builder.size());
    }

    @Test
    void eachBatchHoldsOnlyTheRowsAddedSinceTheLastBuild() {
        final InsertBatch.Builder builder = InsertBatch.builder(ROUTES, COLUMNS);

        final InsertBatch first = builder.add(new Object[]{"11", "Downtown"}, "BusRoute.csv:2").build();
        final InsertBatch second = builder.add(new Object[]{"11", "Polo Park"}, "BusRoute.csv:3").build();

        assertEquals(List.of("BusRoute.csv:2"), first.origins());
        assertEquals(List.of("BusRoute.csv:3"), second.origins());
    }

    @Test
    void addingRowsAfterABuildLeavesThatBatchAsItWas() {
        final InsertBatch.Builder builder = InsertBatch.builder(ROUTES, COLUMNS);
        final InsertBatch batch = builder.add(new Object[]{"11", "Downtown"}, "BusRoute.csv:2").build();

        builder.add(new Object[]{"11", "Polo Park"}, "BusRoute.csv:3");

        assertEquals(1, batch.size());
        assertEquals(List.of("BusRoute.csv:2"), batch.origins());
    }
}
