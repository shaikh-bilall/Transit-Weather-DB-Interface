package transitWeatherProject.loader;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import transitWeatherProject.schema.TableSchema;
import transitWeatherProject.utils.Stopwatch;

final class TableLoader {

    private final Connection connection;
    private final int batchSize;
    private final LoadProgress progress;

    TableLoader(Connection connection, int batchSize, LoadProgress progress) {
        this.connection = connection;
        this.batchSize = batchSize;
        this.progress = progress;
    }

    TableStats load(TableSchema table, List<Path> paths) throws SQLException, IOException {
        TableStats stats = new TableStats(table.name);
        if (paths.isEmpty()) {
            progress.noFiles(table.name);
            return stats;
        }
        CsvFileLoader fileLoader = new CsvFileLoader(connection, batchSize, table, stats);
        for (Path path : paths) {
            loadFile(fileLoader, table, path);
        }
        return stats;
    }

    private void loadFile(CsvFileLoader fileLoader, TableSchema table, Path path) throws SQLException, IOException {
        Stopwatch stopwatch = Stopwatch.start();
        long rows = fileLoader.load(path);
        progress.fileLoaded(table.name, path, rows, stopwatch.elapsedSeconds());
    }
}
