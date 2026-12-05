package transitWeatherProject.logic.domain;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks the domain objects a load is planned, run and reported with.
 */
class LoadObjectsTest {

    private static final TableSchema ROUTES = new TableSchema(
        "BusRoute",
        new TableColumns(
            List.of("RouteNumber", "RouteDestination"),
            Set.of("RouteNumber", "RouteDestination"),
            List.of("RouteNumber", "RouteDestination")
        ),
        List.of()
    );

    // Checks that a record keeps its own unmodifiable copy of a list it was given.
    private static <T, R> void assertKeepsItsOwnCopy(
        final List<T> source,
        final T extra,
        final Function<List<T>, R> make,
        final Function<R, List<T>> get
    ) {
        final List<T> given = new ArrayList<>(source);
        final R stored = make.apply(given);
        given.add(extra);

        assertEquals(source, get.apply(stored));
        assertThrows(
            UnsupportedOperationException.class,
            () -> get.apply(stored).add(extra)
        );
    }

    // ---------- immutable copies ----------

    @Test
    void aLoadKeepsItsOwnCopyOfTheStepsStillToRun() {
        assertKeepsItsOwnCopy(
            List.<LoadStep>of(new IndexStep()),
            new IndexStep(),
            steps -> new Load(steps, new LoadReport(List.of())),
            Load::remaining
        );
    }

    @Test
    void aReportKeepsItsOwnCopyOfTheTables() {
        assertKeepsItsOwnCopy(
            List.of(new TableStats("BusRoute")),
            new TableStats("BusStop"),
            LoadReport::new,
            LoadReport::tables
        );
    }

    @Test
    void aTableStepKeepsItsOwnCopyOfTheFiles() {
        assertKeepsItsOwnCopy(
            List.of(Path.of("BusRoute.csv")),
            Path.of("BusRoute-2023-09.csv"),
            files -> new LoadTableStep(ROUTES, files),
            LoadTableStep::files
        );
    }

    @Test
    void aCleanupStepKeepsItsOwnCopyOfTheTables() {
        assertKeepsItsOwnCopy(
            List.of(ROUTES),
            ROUTES,
            ForeignKeyCleanupStep::new,
            ForeignKeyCleanupStep::tables
        );
    }

    @Test
    void aBatchOutcomeKeepsItsOwnCopyOfTheRejectedRows() {
        assertKeepsItsOwnCopy(
            List.of(new RejectedRow("reason", "a.csv:2")),
            new RejectedRow("reason", "a.csv:3"),
            rejected -> new BatchOutcome(1, 0, rejected),
            BatchOutcome::rejected
        );
    }

    @Test
    void removedRowsKeepTheirOwnCopyOfTheSampleKeys() {
        assertKeepsItsOwnCopy(
            List.of("10001"),
            "10002",
            keys -> new RemovedRows(1, keys),
            RemovedRows::sampleKeys
        );
    }

    // ---------- loads in progress ----------

    @Test
    void aLoadWithStepsLeftIsNotFinishedAndRunsTheFirstNext() {
        final LoadStep first = new LoadTableStep(ROUTES, List.of());
        final LoadStep second = new IndexStep();

        final Load load = new Load(List.of(first, second), new LoadReport(List.of()));

        assertFalse(load.finished());
        assertSame(first, load.nextStep());
    }

    @Test
    void aLoadWithNoStepsLeftIsFinished() {
        assertTrue(new Load(List.of(), new LoadReport(List.of())).finished());
    }

    // ---------- reasons ----------

    @Test
    void aTallyCountsRowsByReason() {
        final ReasonTally tally = new ReasonTally();

        tally.add("duplicate", "a.csv:2");
        tally.add("duplicate", "a.csv:3");
        tally.add("missing", 5, List.of("b.csv:9"));

        assertEquals(Map.of("duplicate", 2L, "missing", 5L), tally.byReason());
        assertEquals(7, tally.total());
    }

    @Test
    void aTallyKeepsAtMostAFewSamplesForEachReason() {
        final ReasonTally tally = new ReasonTally();

        for (int i = 0; i <= ReasonTally.SAMPLES_PER_REASON; i++) {
            tally.add("duplicate", "a.csv:" + i);
        }

        assertEquals(ReasonTally.SAMPLES_PER_REASON, tally.samples("duplicate").size());
    }

    @Test
    void aTallyHasNoSamplesForAReasonItDidNotCount() {
        final ReasonTally tally = new ReasonTally();
        tally.add("duplicate", "a.csv:2");

        assertEquals(List.of(), tally.samples("missing"));
    }

    @Test
    void anEmptyTallyCountsNothing() {
        final ReasonTally tally = new ReasonTally();

        assertEquals(0, tally.total());
        assertTrue(tally.byReason().isEmpty());
    }

    // ---------- table counts ----------

    @Test
    void aTablesCountsStartAtZero() {
        final TableStats stats = new TableStats("BusRoute");

        assertEquals("BusRoute", stats.table);
        assertEquals(0, stats.filesRead);
        assertEquals(0, stats.rowsRead);
        assertEquals(0, stats.inserted);
        assertEquals(0, stats.skippedExisting);
        assertEquals(0, stats.rejected().total());
        assertEquals(0, stats.removed().total());
    }

    @Test
    void recordingBatchOutcomesAddsToTheCounts() {
        final TableStats stats = new TableStats("BusRoute");

        stats.record(new BatchOutcome(3, 1, List.of(new RejectedRow("too long", "BusRoute.csv:4"))));
        stats.record(new BatchOutcome(2, 2, List.of(new RejectedRow("too long", "BusRoute.csv:9"))));

        assertEquals(5, stats.inserted);
        assertEquals(3, stats.skippedExisting);
        assertEquals(Map.of("too long", 2L), stats.rejected().byReason());
        assertEquals(
            Set.of("BusRoute.csv:4", "BusRoute.csv:9"),
            Set.copyOf(stats.rejected().samples("too long"))
        );
    }
}
