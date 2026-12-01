package transitWeatherProject.loader;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;
import transitWeatherProject.csv.CsvReader;
import transitWeatherProject.schema.TableSchema;

final class CsvFileLoader {

    private final Connection connection;
    private final int batchSize;
    private final TableSchema table;
    private final TableStats stats;

    CsvFileLoader(Connection connection, int batchSize, TableSchema table, TableStats stats) {
        this.connection = connection;
        this.batchSize = batchSize;
        this.table = table;
        this.stats = stats;
    }

    long load(Path path) throws SQLException, IOException {
        long rowsRead;
        try (CsvReader csv = new CsvReader(path);
             InsertBatcher insert = new InsertBatcher(connection, table, HeaderValidator.validate(table, csv), stats)) {
            rowsRead = insertAllRows(csv, insert, new RowConverter(table, csv.header()));
        }
        stats.filesRead++;
        return rowsRead;
    }

    private long insertAllRows(CsvReader csv, InsertBatcher insert, RowConverter converter)
            throws SQLException, IOException {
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
