package transitWeatherProject.app;

import com.google.common.base.Preconditions;
import java.io.PrintStream;
import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import transitWeatherProject.loader.ReasonTally;
import transitWeatherProject.loader.TableStats;

final class LoadSummaryPrinter {

    private final PrintStream out;

    LoadSummaryPrinter(PrintStream out) {
        Preconditions.checkNotNull(out, "LoadSummaryPrinter: out must not be null");
        this.out = out;
    }

    void print(Map<String, TableStats> stats) {
        Preconditions.checkNotNull(stats, "LoadSummaryPrinter.print: stats must not be null");
        Collection<TableStats> tables = stats.values();
        out.println();
        printTotals(tables);
        printReasons(tables, TableStats::rejected, "Rejected %s rows:");
        printReasons(tables, TableStats::removed, "Removed %s rows (foreign-key check after loading):");
        out.println();
    }

    private void printTotals(Collection<TableStats> tables) {
        out.printf("%-16s %14s %14s %16s %12s %12s%n", "Table", "Rows read", "Inserted",
                "Already present", "Rejected", "Removed");
        for (TableStats ts : tables) {
            out.printf("%-16s %,14d %,14d %,16d %,12d %,12d%n", ts.table, ts.rowsRead,
                    ts.inserted, ts.skippedExisting, ts.rejected().total(), ts.removed().total());
        }
    }

    private void printReasons(Collection<TableStats> tables, Function<TableStats, ReasonTally> tally,
                              String headingFormat) {
        for (TableStats ts : tables) {
            ReasonTally reasons = tally.apply(ts);
            if (!reasons.byReason().isEmpty()) {
                out.println();
                out.println(String.format(headingFormat, ts.table));
                printReasonLines(reasons);
            }
        }
    }

    private void printReasonLines(ReasonTally reasons) {
        for (Map.Entry<String, Long> e : reasons.byReason().entrySet()) {
            out.printf("  %,12d  %s   e.g. %s%n", e.getValue(), e.getKey(),
                    String.join(", ", reasons.samples(e.getKey())));
        }
    }
}
