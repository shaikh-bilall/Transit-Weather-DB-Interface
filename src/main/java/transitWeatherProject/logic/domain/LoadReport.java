package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;
import java.util.List;
import transitWeatherProject.loader.TableStats;

public record LoadReport(List<TableStats> tables) {

    public LoadReport {
        checkLoadReport(tables);
        tables = List.copyOf(tables);
    }

    private static void checkLoadReport(List<TableStats> tables) {
        Preconditions.checkNotNull(tables, "LoadReport: tables must not be null");
    }
}
