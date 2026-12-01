package transitWeatherProject.logic;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import transitWeatherProject.csv.exceptions.DuplicateCsvColumnException;
import transitWeatherProject.csv.exceptions.MissingCsvHeaderException;
import transitWeatherProject.csv.exceptions.RowNarrowerThanHeaderException;
import transitWeatherProject.csv.exceptions.RowWiderThanHeaderException;
import transitWeatherProject.csv.exceptions.UnterminatedQuotedFieldException;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.logic.domain.TableStats;
import transitWeatherProject.logic.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.logic.exceptions.UnknownCsvColumnException;

final class TableLoader {

    private final int batchSize;

    TableLoader(int batchSize) {
        Preconditions.checkArgument(batchSize > 0, "TableLoader: batchSize must be positive");
        this.batchSize = batchSize;
    }

    TableStats load(TableSchema table, List<Path> paths)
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
