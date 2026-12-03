package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

import java.util.List;

/**
 * The summary of a load, one {@link TableStats} per table.
 * This class stores an immutable copy of the data and does not allow any modifications.
 *
 * @param tables the counts for each table
 */
public record LoadReport(
    List<TableStats> tables
) {

    /**
     * Stores the summary of a load.
     *
     * @param tables the counts for each table
     */
    public LoadReport {
        checkLoadReport(tables);

        tables = List.copyOf(tables);
    }

    // Checks that the tables are given.
    private static void checkLoadReport(
        final List<TableStats> tables
    ) {
        Preconditions.checkNotNull(
            tables,
            "LoadReport: tables must not be null"
        );
    }
}
