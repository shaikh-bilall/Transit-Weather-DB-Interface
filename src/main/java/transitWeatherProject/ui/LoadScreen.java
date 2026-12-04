package transitWeatherProject.ui;

import com.google.common.base.Preconditions;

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

import java.io.IOException;
import java.io.PrintStream;
import java.sql.SQLException;

/**
 * Deleting all data, repopulating, and adding data.
 */
final class LoadScreen {

    /**
     * Whether the application can carry on after a load.
     */
    enum Outcome {
        /**
         * The application carries on.
         */
        CONTINUE,
        /**
         * The application stops, since nothing can be loaded until the user fixes a problem.
         */
        STOP
    }

    private final Application app;
    private final Prompter prompter;
    private final PrintStream out;
    private final Messages messages;

    /**
     * Starts the screen over an application.
     *
     * @param app      the application
     * @param prompter what reads the user's answers
     * @param out      the output
     * @param messages the output errors are written to
     */
    LoadScreen(
        final Application app,
        final Prompter prompter,
        final PrintStream out,
        final Messages messages
    ) {
        checkLoadScreen(
            app,
            prompter,
            out,
            messages
        );

        this.app = app;
        this.prompter = prompter;
        this.out = out;
        this.messages = messages;
    }

    /**
     * Deletes all data, once the user confirms.
     *
     * @throws InputClosedException if the input ends
     */
    void deleteAllData()
        throws IOException,
        InputClosedException
    {
        if (!prompter.confirm("This deletes every row in every table.")) {
            out.println("Nothing was deleted.");
        } else {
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
    }

    /**
     * Deletes all data and loads it again from the data folder, once the user confirms.
     *
     * @return whether the application can carry on
     * @throws InputClosedException if the input ends
     */
    Outcome repopulate()
        throws IOException,
        InputClosedException
    {
        final Outcome outcome;
        if (
            !prompter.confirm(
                "This deletes all data and loads it again from the data folder,"
                + " which can take many minutes."
            )
        ) {
            out.println("Nothing was changed.");
            outcome = Outcome.CONTINUE;
        } else {
            outcome = load(true);
        }
        return outcome;
    }

    /**
     * Loads the data folder's rows that aren't in the database yet, once the user confirms.
     *
     * @return whether the application can carry on
     * @throws InputClosedException if the input ends
     */
    Outcome addData()
        throws IOException,
        InputClosedException
    {
        final Outcome outcome;
        if (
            !prompter.confirm(
                "This adds the rows in the data folder that aren't in the database yet,"
                + " which can take many minutes."
            )
        ) {
            out.println("Nothing was changed.");
            outcome = Outcome.CONTINUE;
        } else {
            outcome = load(false);
        }
        return outcome;
    }

    // Checks that the application, prompter and outputs are given.
    private static void checkLoadScreen(
        final Application app,
        final Prompter prompter,
        final PrintStream out,
        final Messages messages
    ) {
        Preconditions.checkNotNull(
            app,
            "LoadScreen: app must not be null"
        );
        Preconditions.checkNotNull(
            prompter,
            "LoadScreen: prompter must not be null"
        );
        Preconditions.checkNotNull(
            out,
            "LoadScreen: out must not be null"
        );
        Preconditions.checkNotNull(
            messages,
            "LoadScreen: messages must not be null"
        );
    }

    // Runs a load one step at a time, showing each step and then the summary.
    private Outcome load(
        final boolean reset
    ) {
        final Stopwatch stopwatch = Stopwatch.start();
        Outcome outcome;
        try {
            out.println("Checking the data folder...");
            Load load = (reset) ? app.startRepopulate() : app.startAddingData();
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
            outcome = Outcome.CONTINUE;
        } catch (MissingDbDirectoryException e) {
            messages.error(
                "The data folder has no db folder, so nothing changed. Copy data/db/ there and restart."
            );
            outcome = Outcome.STOP;
        } catch (SingleFileAndMonthlyShardsException e) {
            outcome = failed(
                reset,
                "A table has both a single CSV file and monthly files; keep one or the other."
            );
        } catch (TableWithoutPrimaryKeyException e) {
            outcome = failed(reset, "A table in the database has no primary key.");
        } catch (ForeignKeyToMissingTableException e) {
            outcome = failed(reset, "A foreign key in the database references a table that doesn't exist.");
        } catch (ForeignKeyCycleException e) {
            outcome = failed(reset, "The database's foreign keys form a cycle.");
        } catch (MissingCsvHeaderException e) {
            outcome = failed(reset, "A CSV file has no header row.");
        } catch (DuplicateCsvColumnException e) {
            outcome = failed(reset, "A CSV header names the same column twice.");
        } catch (UnterminatedQuotedFieldException e) {
            outcome = failed(reset, "A CSV file ends inside a quoted field.");
        } catch (RowWiderThanHeaderException e) {
            outcome = failed(reset, "A CSV row has more fields than its header.");
        } catch (RowNarrowerThanHeaderException e) {
            outcome = failed(reset, "A CSV row has fewer fields than its header.");
        } catch (UnknownCsvColumnException e) {
            outcome = failed(reset, "A CSV file has a column its table doesn't have.");
        } catch (MissingRequiredCsvColumnException e) {
            outcome = failed(reset, "A CSV file lacks a column its table requires.");
        } catch (SQLException e) {
            outcome = failed(reset, "The database reported an error: " + e.getMessage());
        } catch (IOException e) {
            outcome = failed(reset, "A file couldn't be read: " + e.getMessage());
        }
        return outcome;
    }

    // Explains why a load stopped and what it left in the database.
    private Outcome failed(
        final boolean reset,
        final String problem
    ) {
        messages.error("The load stopped: " + problem);
        if (reset) {
            messages.error(
                "The earlier data is gone; the tables hold only the rows loaded so far."
                + " Fix it and repopulate."
            );
        } else {
            messages.error(
                "The rows already there and those loaded so far were kept."
                + " Fix it and add the data again."
            );
        }
        return Outcome.CONTINUE;
    }

    // Describes a step before it runs.
    private static String describe(
        final LoadStep step
    ) {
        return switch (step) {
            case LoadTableStep table -> String.format(
                "Loading %s (%d file%s)...",
                table.table().name,
                table.files().size(),
                (table.files().size() == 1) ? "" : "s"
            );
            case ForeignKeyCleanupStep _ -> "Checking foreign keys...";
            case IndexStep _ -> "Building indexes and statistics...";
        };
    }
}
