package transitWeatherProject.ui;

import com.google.common.base.Preconditions;

import transitWeatherProject.app.Application;
import transitWeatherProject.ui.exceptions.InputClosedException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Set;

/**
 * The terminal interface: a main menu that comes back after every action until the user quits.
 */
public final class TerminalUi {

    // Deleting can't be undone, so it is chosen by typing the whole word and then confirmed.
    private static final String REPOPULATE = "repopulate";
    private static final String DELETE = "delete";
    private static final Set<String> QUIT = Set.of("q", "quit", "exit");

    private static final String HELP = """
        ================================================================================
        Menu options
        ------------
        [r] Run a predefined query.
        [b] Browse a table.
        [a] Add new data from the data folder.
        [repopulate] Delete all data and load it again (type the whole word).
        [delete] Delete all data (type the whole word).
        [h] Show this help.
        [q] Quit.

        Queries
        -------
        Predefined queries answer questions about schedule reliability, pass-ups and
        the weather. Browse a table shows the rows of one table, filtered by the values
        you choose. Pick one by its number, or press Enter to go back.

        Parameters
        ----------
        Each query asks for its parameters one at a time and shows the current value in
        brackets; press Enter to keep it. Dates are written YYYY-MM-DD and times HH:MM.
        A date range starts as the first and last date in the database. A text filter,
        such as a route number or a neighbourhood, must match a value in the data
        exactly; leave it blank to include everything. A value that can't be used, or
        could only match nothing, is explained and asked for again.

        Results
        -------
        Results show at most a fixed number of rows, and say so when more rows match;
        change the parameters to see others. A result with a single row is shown in full.

        Loading data
        ------------
        Add new data loads only the rows in the data folder that aren't in the database
        yet, such as a new academic year. Repopulate deletes all data and loads the
        data folder again. Delete all data empties every table. Each one asks you to
        confirm first. Loading a full academic year takes many minutes.

        Messages
        --------
        Green lines say an action completed. Red lines say something didn't: a step
        that failed, an answer that can't be used, or an action that was declined.
        ================================================================================""";

    private final Application app;
    private final Prompter prompter;
    private final PrintStream out;
    private final Report report;
    private final Banner banner;
    private final QueryScreen queries;
    private final LoadScreen loads;

    /**
     * Starts the interface over an application.
     *
     * @param app      the application
     * @param in       the user's input
     * @param out      the output
     * @param database which database the application works on, as the header names it
     */
    public TerminalUi(
        final Application app,
        final BufferedReader in,
        final PrintStream out,
        final String database
    ) {
        checkTerminalUi(
            app,
            in,
            out,
            database
        );

        final Terminal terminal = Terminal.forOutput(out);
        this.app = app;
        this.out = out;
        this.report = new Report(out, terminal);
        this.banner = new Banner(terminal, database);
        this.prompter = new Prompter(in, out, report);
        this.queries = new QueryScreen(app, prompter, out, report);
        this.loads = new LoadScreen(app, prompter, out, report, banner);
    }

    /**
     * Reports a problem that stops the application before the interface starts.
     *
     * @param err     the output errors are written to
     * @param problem what went wrong
     */
    public static void startupFailure(
        final PrintStream err,
        final String problem
    ) {
        Preconditions.checkNotNull(
            err,
            "TerminalUi.startupFailure: err must not be null"
        );
        Preconditions.checkNotNull(
            problem,
            "TerminalUi.startupFailure: problem must not be null"
        );

        new Report(err, Terminal.forOutput(err)).failure("Startup", problem);
    }

    /**
     * Runs until the user quits or their input ends.
     *
     * @return {@code false} if the application had to stop because of a problem the user must fix first
     */
    public boolean run()
        throws IOException
    {
        boolean finished;
        if (!prepareDatabase()) {
            finished = false;
        } else {
            out.println(banner.header(banner.status(app)));
            try {
                finished = menu();
            } catch (InputClosedException e) {
                finished = true;
            }
        }
        return finished;
    }

    // Creates the tables if the database has none, and tells whether the database can be used.
    private boolean prepareDatabase() {
        boolean prepared = false;
        try {
            app.createTablesIfMissing();
            prepared = true;
        } catch (SQLException e) {
            report.failure("Startup", "The database couldn't be opened: " + e.getMessage());
        } catch (IOException e) {
            report.failure("Startup", "The schema couldn't be read: " + e.getMessage());
        }
        return prepared;
    }

    // Shows the main menu until the user quits, and tells whether a load had to stop the application.
    private boolean menu()
        throws IOException,
        InputClosedException
    {
        boolean quit = false;
        boolean stopped = false;
        do {
            out.println();
            out.println("[r] Run a predefined query");
            out.println("[b] Browse a table");
            out.println("[a] Add new data from the data folder");
            out.println("[" + REPOPULATE + "] Delete all data and load it again from the data folder");
            out.println("[" + DELETE + "] Delete all data");
            out.println("[h] Help");
            out.println("[q] Quit");
            final String choice = choice();
            if (QUIT.contains(choice)) {
                out.println("Goodbye.");
                quit = true;
            } else {
                stopped = act(choice);
            }
        } while (
            !quit &&
            !stopped
        );
        return !stopped;
    }

    // Asks for a main-menu choice until something is typed.
    private String choice()
        throws IOException,
        InputClosedException
    {
        String choice;
        do {
            choice = prompter.ask("> ").toLowerCase(Locale.ROOT);
        } while (choice.isEmpty());
        return choice;
    }

    // Carries out one main-menu choice, and tells whether a load had to stop the application.
    private boolean act(
        final String choice
    )
        throws IOException,
        InputClosedException
    {
        boolean stopped = false;
        switch (choice) {
            case "r" -> queries.show("Predefined queries", app.predefinedQueries());
            case "b" -> queries.show("Tables", app.browseQueries());
            case "a" -> stopped = loads.addData() == LoadScreen.Outcome.STOP;
            case REPOPULATE -> stopped = loads.repopulate() == LoadScreen.Outcome.STOP;
            case DELETE -> loads.deleteAllData();
            case "h" -> {
                out.println();
                out.println(HELP);
            }
            default -> report.mistake(
                "Unknown option",
                "'" + choice + "'. Enter r, b, a, " + REPOPULATE + ", " + DELETE + ", h, or q."
            );
        }
        return stopped;
    }

    // Checks that the application, input, output and database name are given.
    private static void checkTerminalUi(
        final Application app,
        final BufferedReader in,
        final PrintStream out,
        final String database
    ) {
        Preconditions.checkNotNull(
            app,
            "TerminalUi: app must not be null"
        );
        Preconditions.checkNotNull(
            in,
            "TerminalUi: in must not be null"
        );
        Preconditions.checkNotNull(
            out,
            "TerminalUi: out must not be null"
        );
        Preconditions.checkNotNull(
            database,
            "TerminalUi: database must not be null"
        );
    }
}
