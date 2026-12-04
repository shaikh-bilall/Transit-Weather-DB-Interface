package transitWeatherProject.ui;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.LoadReport;
import transitWeatherProject.logic.domain.ReasonTally;
import transitWeatherProject.logic.domain.TableStats;

import java.io.PrintStream;
import java.util.Collection;
import java.util.Map;
import java.util.function.Function;

/**
 * Shows the summary of a load.
 */
final class LoadSummaryPrinter {

    private final PrintStream out;

    /**
     * Starts showing summaries on an output.
     *
     * @param out the output
     */
    LoadSummaryPrinter(
        final PrintStream out
    ) {
        checkLoadSummaryPrinter(out);

        this.out = out;
    }

    /**
     * Shows each table's counts, then why rows were rejected or removed.
     *
     * @param report the load's report
     */
    void print(
        final LoadReport report
    ) {
        Preconditions.checkNotNull(
            report,
            "LoadSummaryPrinter.print: report must not be null"
        );

        final Collection<TableStats> tables = report.tables();
        out.println();
        printTotals(tables);
        printReasons(tables, TableStats::rejected, "Rejected %s rows:");
        printReasons(tables, TableStats::removed, "Removed %s rows (foreign-key check after loading):");
        out.println();
    }

    // Checks that the output is given.
    private static void checkLoadSummaryPrinter(
        final PrintStream out
    ) {
        Preconditions.checkNotNull(
            out,
            "LoadSummaryPrinter: out must not be null"
        );
    }

    // Shows each table's counts as a table.
    private void printTotals(
        final Collection<TableStats> tables
    ) {
        out.printf(
            "%-16s %14s %14s %16s %12s %12s%n",
            "Table", "Rows read", "Inserted", "Already present", "Rejected", "Removed"
        );
        for (TableStats tableStats : tables) {
            out.printf(
                "%-16s %,14d %,14d %,16d %,12d %,12d%n",
                tableStats.table,
                tableStats.rowsRead,
                tableStats.inserted,
                tableStats.skippedExisting,
                tableStats.rejected().total(),
                tableStats.removed().total()
            );
        }
    }

    // Shows one kind of reason for each table that has any.
    private void printReasons(
        final Collection<TableStats> tables,
        final Function<TableStats, ReasonTally> tally,
        final String headingFormat
    ) {
        for (TableStats tableStats : tables) {
            final ReasonTally reasons = tally.apply(tableStats);
            if (!reasons.byReason().isEmpty()) {
                out.println();
                out.println(String.format(headingFormat, tableStats.table));
                printReasonLines(reasons);
            }
        }
    }

    // Shows each reason with its count and a few samples.
    private void printReasonLines(
        final ReasonTally reasons
    ) {
        for (Map.Entry<String, Long> entry : reasons.byReason().entrySet()) {
            out.printf(
                "  %,12d  %s   e.g. %s%n",
                entry.getValue(),
                entry.getKey(),
                String.join(", ", reasons.samples(entry.getKey()))
            );
        }
    }
}
