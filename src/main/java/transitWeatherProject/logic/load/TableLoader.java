package transitWeatherProject.logic.load;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.logic.domain.TableStats;
import transitWeatherProject.logic.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.logic.exceptions.UnknownCsvColumnException;
import transitWeatherProject.logic.load.csv.exceptions.DuplicateCsvColumnException;
import transitWeatherProject.logic.load.csv.exceptions.MissingCsvHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowNarrowerThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowWiderThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.UnterminatedQuotedFieldException;

public final class TableLoader {

    private final int batchSize;

    public TableLoader(int batchSize) {
        Preconditions.checkArgument(batchSize > 0, "TableLoader: batchSize must be positive");
        this.batchSize = batchSize;
    }

    public TableStats load(TableSchema table, List<Path> paths)
            throws SQLException, IOException, MissingCsvHeaderException, DuplicateCsvColumnException,
            UnterminatedQuotedFieldException, RowWiderThanHeaderException, RowNarrowerThanHeaderException,
            UnknownCsvColumnException, MissingRequiredCsvColumnException {
        Preconditions.checkNotNull(table, "TableLoader.load: table must not be null");
        Preconditions.checkNotNull(paths, "TableLoader.load: paths must not be null");
        TableStats stats = new TableStats(table.name);
        if (paths.isEmpty()) {
            return stats;
        }
        CsvFileLoader fileLoader = new CsvFileLoader(batchSize, table, stats);
        for (Path path : paths) {
            fileLoader.load(path);
        }
        return stats;
    }
}
