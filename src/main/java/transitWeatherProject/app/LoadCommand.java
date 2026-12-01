package transitWeatherProject.app;

import java.io.IOException;
import java.io.PrintStream;
import java.sql.Connection;
import java.sql.SQLException;
import transitWeatherProject.database.SchemaManager;
import transitWeatherProject.database.SqliteConnections;
import transitWeatherProject.datafiles.TableFiles;
import transitWeatherProject.loader.DatabaseLoader;

final class LoadCommand {

    private final PrintStream out;

    LoadCommand(PrintStream out) {
        this.out = out;
    }

    void run(LoaderOptions options) throws SQLException, IOException {
        TableFiles files = new TableFiles(options.dataDir());
        try (Connection connection = SqliteConnections.openWithForeignKeys(options.database())) {
            prepareSchema(connection, options);
            DatabaseLoader loader = new DatabaseLoader(connection, options.batchSize(), out);
            loader.load(files);
            new LoadSummaryPrinter(out).print(loader.stats());
        }
    }

    private void prepareSchema(Connection connection, LoaderOptions options) throws SQLException, IOException {
        String database = options.database().toAbsolutePath().toString();
        boolean empty = !SchemaManager.hasTables(connection);
        if (options.reset() || empty) {
            out.println((empty ? "Creating schema in " : "Resetting ") + database);
            SchemaManager.recreateTables(connection);
        } else {
            out.println("Adding to existing " + database);
        }
    }
}
