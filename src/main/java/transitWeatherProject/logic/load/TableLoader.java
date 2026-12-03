package transitWeatherProject.logic.load;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.logic.domain.TableStats;
import transitWeatherProject.logic.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.logic.exceptions.UnknownCsvColumnException;
import transitWeatherProject.logic.load.csv.exceptions.DuplicateCsvColumnException;
import transitWeatherProject.logic.load.csv.exceptions.MissingCsvHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowNarrowerThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowWiderThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.UnterminatedQuotedFieldException;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;

/**
 * Loads one table from its CSV files.
 */
public final class TableLoader {

    private final int batchSize;

    /**
     * Starts a loader that saves rows in batches of the given size.
     *
     * @param batchSize the number of rows saved together
     */
    public TableLoader(
        final int batchSize
    ) {
        checkTableLoader(batchSize);

        this.batchSize = batchSize;
    }

    /**
     * Loads one table from its files.
     *
     * @param table the table to load
     * @param paths the files that hold its rows
     * @return the table's counts
     * @throws MissingCsvHeaderException if a file has no header row
     * @throws DuplicateCsvColumnException if a header names a column twice
     * @throws UnterminatedQuotedFieldException if a file ends inside a quoted field
     * @throws RowWiderThanHeaderException if a row has more fields than its header
     * @throws RowNarrowerThanHeaderException if a row has fewer fields than its header
     * @throws UnknownCsvColumnException if a header names a column the table doesn't have
     * @throws MissingRequiredCsvColumnException if a header lacks a column the table requires
     */
    public TableStats load(
        final TableSchema table,
        final List<Path> paths
    )
        throws SQLException,
        IOException,
        MissingCsvHeaderException,
        DuplicateCsvColumnException,
        UnterminatedQuotedFieldException,
        RowWiderThanHeaderException,
        RowNarrowerThanHeaderException,
        UnknownCsvColumnException,
        MissingRequiredCsvColumnException
    {
        Preconditions.checkNotNull(
            table,
            "TableLoader.load: table must not be null"
        );
        Preconditions.checkNotNull(
            paths,
            "TableLoader.load: paths must not be null"
        );

        final TableStats stats = new TableStats(table.name);
        if (!paths.isEmpty()) {
            final CsvFileLoader fileLoader = new CsvFileLoader(batchSize, table, stats);
            for (Path path : paths) {
                fileLoader.load(path);
            }
        }

        return stats;
    }

    // Checks that the batch size is positive.
    private static void checkTableLoader(
        final int batchSize
    ) {
        Preconditions.checkArgument(
            batchSize > 0,
            "TableLoader: batchSize must be positive"
        );
    }
}
