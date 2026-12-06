package transitWeatherProject.ui;

import com.google.common.base.Preconditions;

import transitWeatherProject.app.Application;
import transitWeatherProject.logic.domain.ForeignKeyCleanupStep;
import transitWeatherProject.logic.domain.IndexStep;
import transitWeatherProject.logic.domain.Load;
import transitWeatherProject.logic.domain.LoadReport;
import transitWeatherProject.logic.domain.LoadStep;
import transitWeatherProject.logic.domain.LoadTableStep;
import transitWeatherProject.logic.domain.TableStats;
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
import transitWeatherProject.ui.Banner.Stage;
import transitWeatherProject.ui.exceptions.InputClosedException;
import transitWeatherProject.utils.Stopwatch;

import java.io.IOException;
import java.io.PrintStream;
import java.sql.SQLException;
import java.util.EnumSet;
import java.util.Set;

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

    private static final String DELETE = "Delete";
    private static final String LOAD = "Load";
    private static final String CHECK = "Check";
    private static final String INDEX = "Index";
    private static final String REPOPULATE = "Repopulate";
    private static final String ADD_DATA = "Add data";

    private final Application app;
    private final Prompter prompter;
    private final PrintStream out;
    private final Report report;
    private final Banner banner;

    /**
     * Starts the screen over an application.
     *
     * @param app      the application
     * @param prompter what reads the user's answers
     * @param out      the output
     * @param report   where the outcome of each step is reported
     * @param banner   what draws the stages and the status line
     */
    LoadScreen(
        final Application app,
        final Prompter prompter,
        final PrintStream out,
        final Report report,
        final Banner banner
    ) {
        checkLoadScreen(
            app,
            prompter,
            out,
            report,
            banner
        );

        this.app = app;
        this.prompter = prompter;
        this.out = out;
        this.report = report;
        this.banner = banner;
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
        start(EnumSet.of(Stage.DELETE), "Deleting all data");
        if (!prompter.confirm("This deletes every row in every table.")) {
            report.cancelled();
        } else {
            final Stopwatch stopwatch = Stopwatch.start();
            boolean succeeded = false;
            report.progress("Deleting all data...");
            try {
                app.deleteAllData();
                report.success(DELETE, "all data was deleted; the tables are empty.");
                succeeded = true;
            } catch (SQLException e) {
                report.failure(DELETE, "The database couldn't delete the data: " + e.getMessage());
            } catch (IOException e) {
                report.failure(DELETE, "The schema couldn't be read: " + e.getMessage());
            }
            report.finished(DELETE, succeeded, stopwatch.elapsedSeconds());
            out.println(banner.status(app));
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
        start(
            EnumSet.of(Stage.DELETE, Stage.LOAD, Stage.CHECK, Stage.INDEX),
            "Repopulating from the data folder"
        );
        final Outcome outcome;
        if (
            !prompter.confirm(
                "This deletes all data and loads it again from the data folder,"
                + " which can take many minutes."
            )
        ) {
            report.cancelled();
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
        start(
            EnumSet.of(Stage.LOAD, Stage.CHECK, Stage.INDEX),
            "Adding new data from the data folder"
        );
        final Outcome outcome;
        if (
            !prompter.confirm(
                "This adds the rows in the data folder that aren't in the database yet,"
                + " which can take many minutes."
            )
        ) {
            report.cancelled();
            outcome = Outcome.CONTINUE;
        } else {
            outcome = load(false);
        }
        return outcome;
    }

    // Checks that the application, prompter, output, report and banner are given.
    private static void checkLoadScreen(
        final Application app,
        final Prompter prompter,
        final PrintStream out,
        final Report report,
        final Banner banner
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
            report,
            "LoadScreen: report must not be null"
        );
        Preconditions.checkNotNull(
            banner,
            "LoadScreen: banner must not be null"
        );
    }

    // Shows which stages are about to run, and what for.
    private void start(
        final Set<Stage> stages,
        final String heading
    ) {
        out.println();
        out.println(banner.pipe(stages));
        out.println(" " + report.terminal().paint(heading, Terminal.BOLD));
        out.println();
    }

    // Runs a load one step at a time, reporting each step and then the summary.
    private Outcome load(
        final boolean reset
    ) {
        final String operation = (reset) ? REPOPULATE : ADD_DATA;
        final Stopwatch stopwatch = Stopwatch.start();
        Outcome outcome = Outcome.CONTINUE;
        boolean succeeded = false;
        LoadStep running = null;
        try {
            report.progress("Checking the data folder...");
            Load load = (reset) ? app.startRepopulate() : app.startAddingData();
            if (reset) {
                report.success(DELETE, "all data was deleted.");
            }
            while (!load.finished()) {
                running = load.nextStep();
                report.progress(progress(running));
                load = app.runNextStep(load);
                report.success(stage(running), done(running, load.report()));
            }
            report.clearProgress();
            new LoadSummaryPrinter(out, report.terminal()).print(load.report());
            succeeded = true;
        } catch (MissingDbDirectoryException e) {
            report.failure(
                operation,
                "The data folder has no db folder, so nothing changed. Copy data/db/ there and restart."
            );
            outcome = Outcome.STOP;
        } catch (SingleFileAndMonthlyShardsException e) {
            failed(
                reset,
                running,
                "A table has both a single CSV file and monthly files; keep one or the other."
            );
        } catch (TableWithoutPrimaryKeyException e) {
            failed(reset, running, "A table in the database has no primary key.");
        } catch (ForeignKeyToMissingTableException e) {
            failed(reset, running, "A foreign key in the database references a table that doesn't exist.");
        } catch (ForeignKeyCycleException e) {
            failed(reset, running, "The database's foreign keys form a cycle.");
        } catch (MissingCsvHeaderException e) {
            failed(reset, running, "A CSV file has no header row.");
        } catch (DuplicateCsvColumnException e) {
            failed(reset, running, "A CSV header names the same column twice.");
        } catch (UnterminatedQuotedFieldException e) {
            failed(reset, running, "A CSV file ends inside a quoted field.");
        } catch (RowWiderThanHeaderException e) {
            failed(reset, running, "A CSV row has more fields than its header.");
        } catch (RowNarrowerThanHeaderException e) {
            failed(reset, running, "A CSV row has fewer fields than its header.");
        } catch (UnknownCsvColumnException e) {
            failed(reset, running, "A CSV file has a column its table doesn't have.");
        } catch (MissingRequiredCsvColumnException e) {
            failed(reset, running, "A CSV file lacks a column its table requires.");
        } catch (SQLException e) {
            failed(reset, running, "The database reported an error: " + e.getMessage());
        } catch (IOException e) {
            failed(reset, running, "A file couldn't be read: " + e.getMessage());
        }

        if (outcome == Outcome.CONTINUE) {
            report.finished(operation, succeeded, stopwatch.elapsedSeconds());
            out.println(banner.status(app));
        }
        return outcome;
    }

    // Reports why a load stopped, at the step it stopped in, and what it left in the database.
    private void failed(
        final boolean reset,
        final LoadStep running,
        final String problem
    ) {
        final String operation;
        final String subject;
        if (running == null) {
            operation = (reset) ? REPOPULATE : ADD_DATA;
            subject = "";
        } else {
            operation = stage(running);
            subject = (running instanceof LoadTableStep table) ? table.table().name + ": " : "";
        }
        report.failure(operation, subject + problem);
        if (reset) {
            report.consequence(
                "The earlier data is gone; the tables hold only the rows loaded so far."
                + " Fix it and repopulate."
            );
        } else {
            report.consequence(
                "The rows already there and those loaded so far were kept. Fix it and add the data again."
            );
        }
    }

    // Names the stage a step belongs to.
    private static String stage(
        final LoadStep step
    ) {
        return switch (step) {
            case LoadTableStep _ -> LOAD;
            case ForeignKeyCleanupStep _ -> CHECK;
            case IndexStep _ -> INDEX;
        };
    }

    // Describes a step while it runs.
    private static String progress(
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

    // Says what a finished step did, with any rows it couldn't keep highlighted.
    private String done(
        final LoadStep step,
        final LoadReport loadReport
    ) {
        return switch (step) {
            case LoadTableStep table -> loaded(table.table().name, loadReport);
            case ForeignKeyCleanupStep _ -> checked(loadReport);
            case IndexStep _ -> "indexes and statistics built.";
        };
    }

    // Says how many of a table's rows were inserted, already there, or rejected.
    private String loaded(
        final String table,
        final LoadReport loadReport
    ) {
        final StringBuilder loaded = new StringBuilder(table + ": ");
        final TableStats stats = loadReport.tables().stream()
            .filter(candidate -> candidate.table.equals(table))
            .findFirst()
            .orElse(null);
        if (stats == null) {
            loaded.append("no files to load.");
        } else {
            loaded.append(String.format("%,d rows inserted", stats.inserted));
            if (stats.skippedExisting > 0) {
                loaded.append(String.format(", %,d already present", stats.skippedExisting));
            }
            if (stats.rejected().total() > 0) {
                final String rejected = String.format("%,d rejected", stats.rejected().total());
                loaded.append(", ").append(report.highlight(rejected));
            }
            loaded.append(".");
        }
        return loaded.toString();
    }

    // Says how many rows the foreign-key check removed.
    private String checked(
        final LoadReport loadReport
    ) {
        long removed = 0;
        for (TableStats stats : loadReport.tables()) {
            removed += stats.removed().total();
        }
        return (removed == 0)
            ? "no rows removed by the foreign-key check."
            : report.highlight(String.format("%,d rows removed", removed)) + " by the foreign-key check.";
    }
}
