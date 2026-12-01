package transitWeatherProject.loader;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;
import transitWeatherProject.csv.CsvReader;
import transitWeatherProject.csv.exceptions.DuplicateCsvColumnException;
import transitWeatherProject.csv.exceptions.MissingCsvHeaderException;
import transitWeatherProject.csv.exceptions.RowNarrowerThanHeaderException;
import transitWeatherProject.csv.exceptions.RowWiderThanHeaderException;
import transitWeatherProject.csv.exceptions.UnterminatedQuotedFieldException;
import transitWeatherProject.loader.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.loader.exceptions.TableWithoutPrimaryKeyException;
import transitWeatherProject.loader.exceptions.UnknownCsvColumnException;
import transitWeatherProject.schema.TableSchema;

final class CsvFileLoader {

    private final Connection connection;
    private final int batchSize;
    private final TableSchema table;
    private final TableStats stats;

    CsvFileLoader(Connection connection, int batchSize, TableSchema table, TableStats stats) {
        checkCsvFileLoader(connection, batchSize, table, stats);
        this.connection = connection;
        this.batchSize = batchSize;
        this.table = table;
        this.stats = stats;
    }

    long load(Path path)
            throws SQLException, IOException, MissingCsvHeaderException, DuplicateCsvColumnException,
            UnterminatedQuotedFieldException, RowWiderThanHeaderException, RowNarrowerThanHeaderException,
            UnknownCsvColumnException, MissingRequiredCsvColumnException, TableWithoutPrimaryKeyException {
        Preconditions.checkNotNull(path, "CsvFileLoader.load: path must not be null");
        long rowsRead;
        try (CsvReader csv = new CsvReader(path);
             InsertBatcher insert = new InsertBatcher(connection, table, HeaderValidator.validate(table, csv), stats)) {
            rowsRead = insertAllRows(csv, insert, new RowConverter(table, csv.header()));
        }
        stats.filesRead++;
        return rowsRead;
    }

    private static void checkCsvFileLoader(Connection connection, int batchSize, TableSchema table,
                                           TableStats stats) {
        Preconditions.checkNotNull(connection, "CsvFileLoader: connection must not be null");
        Preconditions.checkArgument(batchSize > 0, "CsvFileLoader: batchSize must be positive");
        Preconditions.checkNotNull(table, "CsvFileLoader: table must not be null");
        Preconditions.checkNotNull(stats, "CsvFileLoader: stats must not be null");
    }

    private long insertAllRows(CsvReader csv, InsertBatcher insert, RowConverter converter)
            throws SQLException, IOException, UnterminatedQuotedFieldException, RowWiderThanHeaderException,
            RowNarrowerThanHeaderException {
        String fileName = csv.path().getFileName().toString();
        long rowsRead = 0;
        String[] row;
        while ((row = csv.next()) != null) {
            rowsRead++;
            stats.rowsRead++;
            queueRow(insert, converter, row, fileName + ":" + csv.lineNumber());
            commitIfFull(insert);
        }
        commit(insert);
        return rowsRead;
    }

    // fixme: SQLite lets a non-INTEGER key column hold NULL and turns a NULL INTEGER PRIMARY KEY
    //  into a new rowid, so rows with an empty key field are rejected here before SQLite sees them.
    private void queueRow(InsertBatcher insert, RowConverter converter, String[] row, String origin)
            throws SQLException {
        Optional<String> emptyKeyColumn = converter.firstEmptyKeyColumn(row);
        if (emptyKeyColumn.isPresent()) {
            stats.rejected().add(ViolationReasons.nullPrimaryKey(table, emptyKeyColumn.get()), origin);
            return;
        }
        insert.add(converter.toParameters(row), origin);
    }

    private void commitIfFull(InsertBatcher insert) throws SQLException {
        if (insert.pending() >= batchSize) {
            commit(insert);
        }
    }

    private void commit(InsertBatcher insert) throws SQLException {
        insert.flush();
        connection.commit();
    }
}
