package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;
import java.nio.file.Path;
import java.util.List;

public record LoadTableStep(TableSchema table, List<Path> files) implements LoadStep {

    public LoadTableStep {
        checkLoadTableStep(table, files);
        files = List.copyOf(files);
    }

    private static void checkLoadTableStep(TableSchema table, List<Path> files) {
        Preconditions.checkNotNull(table, "LoadTableStep: table must not be null");
        Preconditions.checkNotNull(files, "LoadTableStep: files must not be null");
    }
}
