package transitWeatherProject.app;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.io.PrintStream;
import java.sql.SQLException;
import transitWeatherProject.csv.exceptions.DuplicateCsvColumnException;
import transitWeatherProject.csv.exceptions.MissingCsvHeaderException;
import transitWeatherProject.csv.exceptions.RowNarrowerThanHeaderException;
import transitWeatherProject.csv.exceptions.RowWiderThanHeaderException;
import transitWeatherProject.csv.exceptions.UnterminatedQuotedFieldException;
import transitWeatherProject.datafiles.TableFiles;
import transitWeatherProject.datafiles.exceptions.MissingDbDirectoryException;
import transitWeatherProject.datafiles.exceptions.SingleFileAndMonthlyShardsException;
import transitWeatherProject.loader.DatabaseLoader;
import transitWeatherProject.loader.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.loader.exceptions.TableWithoutPrimaryKeyException;
import transitWeatherProject.loader.exceptions.UnknownCsvColumnException;
import transitWeatherProject.persistence.Database;
import transitWeatherProject.persistence.Persistence;
import transitWeatherProject.persistence.sqlite.SqliteDatabase;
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
        try (Database database = SqliteDatabase.open(options.database())) {
            Persistence.use(database);
            prepareSchema(database, options);
            DatabaseLoader loader = new DatabaseLoader(options.batchSize(), out);
            loader.load(files);
            new LoadSummaryPrinter(out).print(loader.stats());
        }
    }

    private void prepareSchema(Database database, LoaderOptions options) throws SQLException, IOException {
        String file = options.database().toAbsolutePath().toString();
        boolean empty = database.catalogue().tables().isEmpty();
        if (options.reset() || empty) {
            out.println((empty ? "Creating schema in " : "Resetting ") + file);
            database.schema().recreateTables();
        } else {
            out.println("Adding to existing " + file);
        }
    }
}
