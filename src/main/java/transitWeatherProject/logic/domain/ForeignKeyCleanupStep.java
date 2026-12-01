package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;
import java.util.List;

public record ForeignKeyCleanupStep(List<TableSchema> tables) implements LoadStep {

    public ForeignKeyCleanupStep {
        checkForeignKeyCleanupStep(tables);
        tables = List.copyOf(tables);
    }

    private static void checkForeignKeyCleanupStep(List<TableSchema> tables) {
        Preconditions.checkNotNull(tables, "ForeignKeyCleanupStep: tables must not be null");
    }
}
