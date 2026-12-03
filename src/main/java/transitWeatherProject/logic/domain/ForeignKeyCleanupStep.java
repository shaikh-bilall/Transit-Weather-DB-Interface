package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

import java.util.List;

/**
 * The {@link LoadStep} that removes rows whose references don't hold.
 * This class stores an immutable copy of the data and does not allow any modifications.
 *
 * @param tables the tables to clean up
 */
public record ForeignKeyCleanupStep(
    List<TableSchema> tables
) implements LoadStep {

    /**
     * Stores the cleanup step.
     *
     * @param tables the tables to clean up
     */
    public ForeignKeyCleanupStep {
        checkForeignKeyCleanupStep(tables);

        tables = List.copyOf(tables);
    }

    // Checks that the tables are given.
    private static void checkForeignKeyCleanupStep(
        final List<TableSchema> tables
    ) {
        Preconditions.checkNotNull(
            tables,
            "ForeignKeyCleanupStep: tables must not be null"
        );
    }
}
