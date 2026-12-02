package transitWeatherProject.ui;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.io.PrintStream;
import java.sql.SQLException;
import transitWeatherProject.app.Application;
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
import transitWeatherProject.logic.load.csv.exceptions.DuplicateCsvColumnException;
import transitWeatherProject.logic.load.csv.exceptions.MissingCsvHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowNarrowerThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowWiderThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.UnterminatedQuotedFieldException;
import transitWeatherProject.logic.load.datafiles.exceptions.MissingDbDirectoryException;
import transitWeatherProject.logic.load.datafiles.exceptions.SingleFileAndMonthlyShardsException;
import transitWeatherProject.ui.exceptions.InputClosedException;
import transitWeatherProject.utils.Stopwatch;

/**
 * Deleting all data, repopulating, and adding data. Each asks for confirmation first.
 * A load runs one step at a time with a message before each, because a full
 * academic year takes many minutes.
 *
 * <p>A missing data folder is found before any table is touched, and it stops the
 * application: nothing else can be loaded until the folder is in place.
 */
final class LoadScreen {

    enum Outcome { CONTINUE, STOP }

    private final Application app;
    private final Prompter prompter;
    private final PrintStream out;
    private final Messages messages;

    LoadScreen(Application app, Prompter prompter, PrintStream out, Messages messages) {
        checkLoadScreen(app, prompter, out, messages);
        this.app = app;
        this.prompter = prompter;
        this.out = out;
        this.messages = messages;
    }

    /**
     * @throws InputClosedException if the input ends
     */
    void deleteAllData() throws IOException, InputClosedException {
        if (!prompter.confirm("This deletes every row in every table.")) {
            out.println("Nothing was deleted.");
            return;
        }
        out.println("Deleting all data...");
        try {
            app.deleteAllData();
            out.println("All data was deleted. The tables are empty.");
        } catch (SQLException e) {
            messages.error("The database couldn't delete the data: " + e.getMessage());
        } catch (IOException e) {
            messages.error("The schema couldn't be read: " + e.getMessage());
        }
    }

    /**
     * @throws InputClosedException if the input ends
     */
    Outcome repopulate() throws IOException, InputClosedException {
        if (!prompter.confirm("This deletes all data and loads it again from the data folder,"
                + " which can take many minutes.")) {
            out.println("Nothing was changed.");
            return Outcome.CONTINUE;
        }
        return load(true);
    }

    /**
     * @throws InputClosedException if the input ends
     */
    Outcome addData() throws IOException, InputClosedException {
        if (!prompter.confirm("This adds the rows in the data folder that aren't in the database yet,"
                + " which can take many minutes.")) {
            out.println("Nothing was changed.");
            return Outcome.CONTINUE;
        }
        return load(false);
    }

    private Outcome load(boolean reset) {
        Stopwatch stopwatch = Stopwatch.start();
        try {
            out.println("Checking the data folder...");
            Load load = reset ? app.startRepopulate() : app.startAddingData();
            if (reset) {
                out.println("All data was deleted.");
            }
            while (!load.finished()) {
                out.println(describe(load.nextStep()));
                out.flush();
                load = app.runNextStep(load);
            }
            new LoadSummaryPrinter(out).print(load.report());
            out.printf("Finished in %.1f s.%n", stopwatch.elapsedSeconds());
            return Outcome.CONTINUE;
        } catch (MissingDbDirectoryException e) {
            messages.error("The data folder has no db folder, so nothing changed. Copy data/db/ there and restart.");
            return Outcome.STOP;
        } catch (SingleFileAndMonthlyShardsException e) {
            return failed(reset, "A table has both a single CSV file and monthly files; keep one or the other.");
        } catch (TableWithoutPrimaryKeyException e) {
            return failed(reset, "A table in the database has no primary key.");
        } catch (ForeignKeyToMissingTableException e) {
            return failed(reset, "A foreign key in the database references a table that doesn't exist.");
        } catch (ForeignKeyCycleException e) {
            return failed(reset, "The database's foreign keys form a cycle.");
        } catch (MissingCsvHeaderException e) {
            return failed(reset, "A CSV file has no header row.");
        } catch (DuplicateCsvColumnException e) {
            return failed(reset, "A CSV header names the same column twice.");
        } catch (UnterminatedQuotedFieldException e) {
            return failed(reset, "A CSV file ends inside a quoted field.");
        } catch (RowWiderThanHeaderException e) {
            return failed(reset, "A CSV row has more fields than its header.");
        } catch (RowNarrowerThanHeaderException e) {
            return failed(reset, "A CSV row has fewer fields than its header.");
        } catch (UnknownCsvColumnException e) {
            return failed(reset, "A CSV file has a column its table doesn't have.");
        } catch (MissingRequiredCsvColumnException e) {
            return failed(reset, "A CSV file lacks a column its table requires.");
        } catch (SQLException e) {
            return failed(reset, "The database reported an error: " + e.getMessage());
        } catch (IOException e) {
            return failed(reset, "A file couldn't be read: " + e.getMessage());
        }
    }

    /**
     * A repopulate deletes the earlier data before it reads any file, so only a load
     * that adds data keeps what was there before.
     */
    private Outcome failed(boolean reset, String problem) {
        messages.error("The load stopped: " + problem);
        if (reset) {
            messages.error("The earlier data is gone; the tables hold only the rows loaded so far."
                    + " Fix it and repopulate.");
        } else {
            messages.error("The rows already there and those loaded so far were kept."
                    + " Fix it and add the data again.");
        }
        return Outcome.CONTINUE;
    }

    private static String describe(LoadStep step) {
        return switch (step) {
            case LoadTableStep table -> String.format("Loading %s (%d file%s)...", table.table().name,
                    table.files().size(), table.files().size() == 1 ? "" : "s");
            case ForeignKeyCleanupStep _ -> "Checking foreign keys...";
            case IndexStep _ -> "Building indexes and statistics...";
        };
    }

    private static void checkLoadScreen(Application app, Prompter prompter, PrintStream out, Messages messages) {
        Preconditions.checkNotNull(app, "LoadScreen: app must not be null");
        Preconditions.checkNotNull(prompter, "LoadScreen: prompter must not be null");
        Preconditions.checkNotNull(out, "LoadScreen: out must not be null");
        Preconditions.checkNotNull(messages, "LoadScreen: messages must not be null");
    }
}
