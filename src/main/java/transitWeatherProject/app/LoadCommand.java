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
import transitWeatherProject.datafiles.exceptions.MissingDbDirectoryException;
import transitWeatherProject.datafiles.exceptions.SingleFileAndMonthlyShardsException;
import transitWeatherProject.logic.LoadLogic;
import transitWeatherProject.logic.TransitWeatherLoadLogic;
import transitWeatherProject.logic.domain.ForeignKeyCleanupStep;
import transitWeatherProject.logic.domain.IndexStep;
import transitWeatherProject.logic.domain.Load;
import transitWeatherProject.logic.domain.LoadStep;
import transitWeatherProject.logic.domain.LoadTableStep;
import transitWeatherProject.logic.exceptions.ForeignKeyCycleException;
import transitWeatherProject.logic.exceptions.ForeignKeyToMissingTableException;
import transitWeatherProject.logic.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.logic.exceptions.TableWithoutPrimaryKeyException;
import transitWeatherProject.logic.exceptions.UnknownCsvColumnException;
import transitWeatherProject.persistence.Database;
import transitWeatherProject.persistence.Persistence;
import transitWeatherProject.persistence.sqlite.SqliteDatabase;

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
        LoadLogic loads = new TransitWeatherLoadLogic(options.dataDir(), options.batchSize());
        loads.checkDataFolder();
        try (Database database = SqliteDatabase.open(options.database())) {
            Persistence.use(database);
            prepareSchema(loads, options);
            Load load = loads.planLoad();
            while (!load.finished()) {
                out.println(describe(load.nextStep()));
                load = loads.runNextStep(load);
            }
            new LoadSummaryPrinter(out).print(load.report());
        }
    }

    private void prepareSchema(LoadLogic loads, LoaderOptions options) throws SQLException, IOException {
        String file = options.database().toAbsolutePath().toString();
        boolean empty = !loads.hasTables();
        if (options.reset() || empty) {
            out.println((empty ? "Creating schema in " : "Resetting ") + file);
            loads.recreateTables();
        } else {
            out.println("Adding to existing " + file);
        }
    }

    private static String describe(LoadStep step) {
        return switch (step) {
            case LoadTableStep table -> String.format("Loading %s (%d files)...", table.table().name,
                    table.files().size());
            case ForeignKeyCleanupStep _ -> "Checking foreign keys...";
            case IndexStep _ -> "Building indexes...";
        };
    }
}
