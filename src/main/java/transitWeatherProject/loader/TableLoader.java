package transitWeatherProject.loader;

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
import transitWeatherProject.loader.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.loader.exceptions.TableWithoutPrimaryKeyException;
import transitWeatherProject.loader.exceptions.UnknownCsvColumnException;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.utils.Stopwatch;

final class TableLoader {

    private final int batchSize;
    private final LoadProgress progress;

    TableLoader(int batchSize, LoadProgress progress) {
        checkTableLoader(batchSize, progress);
        this.batchSize = batchSize;
        this.progress = progress;
    }

    /**
     * @throws TableWithoutPrimaryKeyException if the table has files but no primary key
     */
    TableStats load(TableSchema table, List<Path> paths)
            throws SQLException, IOException, MissingCsvHeaderException, DuplicateCsvColumnException,
            UnterminatedQuotedFieldException, RowWiderThanHeaderException, RowNarrowerThanHeaderException,
            UnknownCsvColumnException, MissingRequiredCsvColumnException, TableWithoutPrimaryKeyException {
        Preconditions.checkNotNull(table, "TableLoader.load: table must not be null");
        Preconditions.checkNotNull(paths, "TableLoader.load: paths must not be null");
        TableStats stats = new TableStats(table.name);
        if (paths.isEmpty()) {
            progress.noFiles(table.name);
            return stats;
        }
        if (table.primaryKey.isEmpty()) {
            throw new TableWithoutPrimaryKeyException();
        }
        CsvFileLoader fileLoader = new CsvFileLoader(batchSize, table, stats);
        for (Path path : paths) {
            loadFile(fileLoader, table, path);
        }
        return stats;
    }

    private static void checkTableLoader(int batchSize, LoadProgress progress) {
        Preconditions.checkArgument(batchSize > 0, "TableLoader: batchSize must be positive");
        Preconditions.checkNotNull(progress, "TableLoader: progress must not be null");
    }

    private void loadFile(CsvFileLoader fileLoader, TableSchema table, Path path)
            throws SQLException, IOException, MissingCsvHeaderException, DuplicateCsvColumnException,
            UnterminatedQuotedFieldException, RowWiderThanHeaderException, RowNarrowerThanHeaderException,
            UnknownCsvColumnException, MissingRequiredCsvColumnException {
        Stopwatch stopwatch = Stopwatch.start();
        long rows = fileLoader.load(path);
        progress.fileLoaded(table.name, path, rows, stopwatch.elapsedSeconds());
    }
}
