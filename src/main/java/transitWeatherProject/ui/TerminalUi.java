package transitWeatherProject.ui;

import com.google.common.base.Preconditions;

import transitWeatherProject.app.Application;
import transitWeatherProject.ui.exceptions.InputClosedException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.sql.SQLException;

/**
 * The terminal interface: a main menu that comes back after every action until the user quits.
 */
public final class TerminalUi {

    private static final String HELP = """
        Predefined queries answer questions about schedule reliability, pass-ups and the weather.
        Browse a table shows the rows of one table, filtered by the values you choose.

        Each query asks for its parameters one at a time and shows the current value in brackets;
        press Enter to keep it. Dates are written YYYY-MM-DD and times HH:MM. A date range starts
        as the first and last date in the database. A text filter, such as a route number or a
        neighbourhood, must match a value in the data exactly; leave it blank to include everything.
        A value that can't be used, or could only match nothing, is explained and asked for again.

        Results show at most a fixed number of rows, and say so when more rows match; change the
        parameters to see others. A result with a single row is shown in full.

        Delete all data empties every table. Repopulate deletes all data and loads the pipeline's
        files from the data folder again; Add new data loads only the rows that aren't in the
        database yet, such as a new academic year. Loading a full academic year takes many minutes.""";

    private final Application app;
    private final Prompter prompter;
    private final PrintStream out;
    private final Messages messages;
    private final QueryScreen queries;
    private final LoadScreen loads;

    /**
     * Starts the interface over an application.
     *
     * @param app the application
     * @param in  the user's input
     * @param out the output
     */
    public TerminalUi(
        final Application app,
        final BufferedReader in,
        final PrintStream out
    ) {
        checkTerminalUi(
            app,
            in,
            out
        );

        this.app = app;
        this.out = out;
        this.messages = Messages.forOutput(out);
        this.prompter = new Prompter(in, out, messages);
        this.queries = new QueryScreen(app, prompter, out, messages);
        this.loads = new LoadScreen(app, prompter, out, messages);
    }

    /**
     * Runs until the user quits or their input ends.
     *
     * @return {@code false} if the application had to stop because of a problem the user must fix first
     */
    public boolean run()
        throws IOException
    {
        out.println("Winnipeg Transit and Weather database");

        boolean finished;
        if (!prepareDatabase()) {
            finished = false;
        } else {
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
            messages.error("The database couldn't be opened: " + e.getMessage());
        } catch (IOException e) {
            messages.error("The schema couldn't be read: " + e.getMessage());
        }
        return prepared;
    }

    // Shows the main menu until the user quits, and tells whether a load had to stop the application.
    private boolean menu()
        throws IOException,
        InputClosedException
    {
        int choice;
        boolean stopped = false;
        do {
            out.println();
            out.println("Main menu");
            out.println("  1. Run a predefined query");
            out.println("  2. Browse a table");
            out.println("  3. Delete all data");
            out.println("  4. Repopulate from the data folder");
            out.println("  5. Add new data from the data folder");
            out.println("  6. Help");
            out.println("  0. Quit");
            choice = prompter.choose(6);
            switch (choice) {
                case 0 -> {
                }
                case 1 -> queries.show("Predefined queries", app.predefinedQueries());
                case 2 -> queries.show("Tables", app.browseQueries());
                case 3 -> loads.deleteAllData();
                case 4 -> stopped = loads.repopulate() == LoadScreen.Outcome.STOP;
                case 5 -> stopped = loads.addData() == LoadScreen.Outcome.STOP;
                default -> {
                    out.println();
                    out.println(HELP);
                }
            }
        } while (
            choice != 0 &&
            !stopped
        );
        return !stopped;
    }

    // Checks that the application, input and output are given.
    private static void checkTerminalUi(
        final Application app,
        final BufferedReader in,
        final PrintStream out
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
    }
}
