package transitWeatherProject.logic.load;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.InsertBatch;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.logic.domain.TableStats;
import transitWeatherProject.logic.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.logic.exceptions.UnknownCsvColumnException;
import transitWeatherProject.logic.load.csv.CsvReader;
import transitWeatherProject.logic.load.csv.exceptions.DuplicateCsvColumnException;
import transitWeatherProject.logic.load.csv.exceptions.MissingCsvHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowNarrowerThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowWiderThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.UnterminatedQuotedFieldException;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Loads the rows of one table's CSV files into the database, in batches.
 */
final class CsvFileLoader {

    private final int batchSize;
    private final TableSchema table;
    private final TableStats stats;

    /**
     * Starts loading files for one table.
     *
     * @param batchSize the number of rows saved together
     * @param table     the table the rows go into
     * @param stats     the table's counts, updated as files load
     */
    CsvFileLoader(
        final int batchSize,
        final TableSchema table,
        final TableStats stats
    ) {
        checkCsvFileLoader(
            batchSize,
            table,
            stats
        );

        this.batchSize = batchSize;
        this.table = table;
        this.stats = stats;
    }

    /**
     * Loads every row of one file.
     *
     * @param path the file to load
     * @return the number of rows read
     * @throws MissingCsvHeaderException if the file has no header row
     * @throws DuplicateCsvColumnException if the header names a column twice
     * @throws UnterminatedQuotedFieldException if the file ends inside a quoted field
     * @throws RowWiderThanHeaderException if a row has more fields than the header
     * @throws RowNarrowerThanHeaderException if a row has fewer fields than the header
     * @throws UnknownCsvColumnException if the header names a column the table doesn't have
     * @throws MissingRequiredCsvColumnException if the header lacks a column the table requires
     */
    long load(
        final Path path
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
            path,
            "CsvFileLoader.load: path must not be null"
        );

        final long rowsRead;
        try (CsvReader csv = new CsvReader(path)) {
            final List<String> columns = HeaderValidator.validate(table, csv);
            final InsertBatch.Builder batch = InsertBatch.builder(table, columns);
            rowsRead = insertAllRows(csv, batch, new RowConverter(table, csv.header()));
        }
        stats.filesRead++;

        return rowsRead;
    }

    // Checks that the batch size is positive and the table and counts are given.
    private static void checkCsvFileLoader(
        final int batchSize,
        final TableSchema table,
        final TableStats stats
    ) {
        Preconditions.checkArgument(
            batchSize > 0,
            "CsvFileLoader: batchSize must be positive"
        );
        Preconditions.checkNotNull(
            table,
            "CsvFileLoader: table must not be null"
        );
        Preconditions.checkNotNull(
            stats,
            "CsvFileLoader: stats must not be null"
        );
    }

    // Saves every row of a file, a batch at a time, and returns how many were read.
    private long insertAllRows(
        final CsvReader csv,
        final InsertBatch.Builder batch,
        final RowConverter converter
    )
        throws SQLException,
        IOException,
        UnterminatedQuotedFieldException,
        RowWiderThanHeaderException,
        RowNarrowerThanHeaderException
    {
        final String fileName = csv.path().getFileName().toString();

        long rowsRead = 0;
        String[] row;
        while ((row = csv.next()) != null) {
            rowsRead++;
            stats.rowsRead++;
            queueRow(batch, converter, row, fileName + ":" + csv.lineNumber());
            saveIfFull(batch);
        }
        save(batch);

        return rowsRead;
    }

    // Adds a row to the batch, or counts it as rejected if its primary key is incomplete.
    private void queueRow(
        final InsertBatch.Builder batch,
        final RowConverter converter,
        final String[] row,
        final String origin
    ) {
        final Optional<String> emptyKeyColumn = converter.firstEmptyKeyColumn(row);
        if (emptyKeyColumn.isPresent()) {
            stats.rejected().add(ViolationReasons.nullPrimaryKey(table, emptyKeyColumn.get()), origin);
        } else {
            batch.add(converter.toParameters(row), origin);
        }
    }

    // Saves the batch once it holds a full batch of rows.
    private void saveIfFull(
        final InsertBatch.Builder batch
    )
        throws SQLException
    {
        if (batch.size() >= batchSize) {
            save(batch);
        }
    }

    // Saves the rows in the batch and adds the outcome to the counts.
    private void save(
        final InsertBatch.Builder batch
    )
        throws SQLException
    {
        if (batch.size() > 0) {
            stats.record(batch.build().save());
        }
    }
}
