package transitWeatherProject.app;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.io.PrintStream;
import java.sql.Connection;
import java.sql.SQLException;
import transitWeatherProject.csv.exceptions.DuplicateCsvColumnException;
import transitWeatherProject.csv.exceptions.MissingCsvHeaderException;
import transitWeatherProject.csv.exceptions.RowNarrowerThanHeaderException;
import transitWeatherProject.csv.exceptions.RowWiderThanHeaderException;
import transitWeatherProject.csv.exceptions.UnterminatedQuotedFieldException;
import transitWeatherProject.database.SchemaManager;
import transitWeatherProject.database.SqliteConnections;
import transitWeatherProject.datafiles.TableFiles;
import transitWeatherProject.datafiles.exceptions.MissingDbDirectoryException;
import transitWeatherProject.datafiles.exceptions.SingleFileAndMonthlyShardsException;
import transitWeatherProject.loader.DatabaseLoader;
import transitWeatherProject.loader.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.loader.exceptions.TableWithoutPrimaryKeyException;
import transitWeatherProject.loader.exceptions.UnknownCsvColumnException;
import transitWeatherProject.schema.exceptions.ForeignKeyCycleException;
import transitWeatherProject.schema.exceptions.ForeignKeyToMissingTableException;

final class LoadCommand {

    private final PrintStream out;

    LoadCommand(PrintStream out) {
        Preconditions.checkNotNull(out, "LoadCommand: out must not be null");
        this.out = out;
    }

    void run(LoaderOptions options)
            throws SQLException, IOException, MissingDbDirectoryException, ForeignKeyToMissingTableException,
            ForeignKeyCycleException, SingleFileAndMonthlyShardsException, MissingCsvHeaderException,
            DuplicateCsvColumnException, UnterminatedQuotedFieldException, RowWiderThanHeaderException,
            RowNarrowerThanHeaderException, UnknownCsvColumnException, MissingRequiredCsvColumnException,
            TableWithoutPrimaryKeyException {
        Preconditions.checkNotNull(options, "LoadCommand.run: options must not be null");
        TableFiles files = new TableFiles(options.dataDir());
        try (Connection connection = SqliteConnections.openWithForeignKeys(options.database())) {
            prepareSchema(connection, options);
            DatabaseLoader loader = new DatabaseLoader(connection, options.batchSize(), out);
            loader.load(files);
            new LoadSummaryPrinter(out).print(loader.stats());
        }
    }

    private void prepareSchema(Connection connection, LoaderOptions options)
            throws SQLException, IOException, ForeignKeyToMissingTableException, ForeignKeyCycleException {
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
