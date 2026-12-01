package transitWeatherProject.logic.load;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Optional;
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

final class CsvFileLoader {

    private final int batchSize;
    private final TableSchema table;
    private final TableStats stats;

    CsvFileLoader(int batchSize, TableSchema table, TableStats stats) {
        checkCsvFileLoader(batchSize, table, stats);
        this.batchSize = batchSize;
        this.table = table;
        this.stats = stats;
    }

    long load(Path path)
            throws SQLException, IOException, MissingCsvHeaderException, DuplicateCsvColumnException,
            UnterminatedQuotedFieldException, RowWiderThanHeaderException, RowNarrowerThanHeaderException,
            UnknownCsvColumnException, MissingRequiredCsvColumnException {
        Preconditions.checkNotNull(path, "CsvFileLoader.load: path must not be null");
        long rowsRead;
        try (CsvReader csv = new CsvReader(path)) {
            InsertBatch.Builder batch = InsertBatch.builder(table, HeaderValidator.validate(table, csv));
            rowsRead = insertAllRows(csv, batch, new RowConverter(table, csv.header()));
        }
        stats.filesRead++;
        return rowsRead;
    }

    private static void checkCsvFileLoader(int batchSize, TableSchema table, TableStats stats) {
        Preconditions.checkArgument(batchSize > 0, "CsvFileLoader: batchSize must be positive");
        Preconditions.checkNotNull(table, "CsvFileLoader: table must not be null");
        Preconditions.checkNotNull(stats, "CsvFileLoader: stats must not be null");
    }

    private long insertAllRows(CsvReader csv, InsertBatch.Builder batch, RowConverter converter)
            throws SQLException, IOException, UnterminatedQuotedFieldException, RowWiderThanHeaderException,
            RowNarrowerThanHeaderException {
        String fileName = csv.path().getFileName().toString();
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

    private void queueRow(InsertBatch.Builder batch, RowConverter converter, String[] row, String origin) {
        Optional<String> emptyKeyColumn = converter.firstEmptyKeyColumn(row);
        if (emptyKeyColumn.isPresent()) {
            stats.rejected().add(ViolationReasons.nullPrimaryKey(table, emptyKeyColumn.get()), origin);
            return;
        }
        batch.add(converter.toParameters(row), origin);
    }

    private void saveIfFull(InsertBatch.Builder batch) throws SQLException {
        if (batch.size() >= batchSize) {
            save(batch);
        }
    }

    private void save(InsertBatch.Builder batch) throws SQLException {
        if (batch.size() > 0) {
            stats.record(batch.build().save());
        }
    }
}
