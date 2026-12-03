package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

import java.nio.file.Path;
import java.util.List;

/**
 * The {@link LoadStep} that loads one table from its files.
 * This class stores an immutable copy of the data and does not allow any modifications.
 *
 * @param table the table to load
 * @param files the files that hold its rows
 */
public record LoadTableStep(
    TableSchema table,
    List<Path> files
) implements LoadStep {

    /**
     * Stores the step for one table.
     *
     * @param table the table to load
     * @param files the files that hold its rows
     */
    public LoadTableStep {
        checkLoadTableStep(table, files);

        files = List.copyOf(files);
    }

    // Checks that the table and its files are given.
    private static void checkLoadTableStep(
        final TableSchema table,
        final List<Path> files
    ) {
        Preconditions.checkNotNull(
            table,
            "LoadTableStep: table must not be null"
        );
        Preconditions.checkNotNull(
            files,
            "LoadTableStep: files must not be null"
        );
    }
}
