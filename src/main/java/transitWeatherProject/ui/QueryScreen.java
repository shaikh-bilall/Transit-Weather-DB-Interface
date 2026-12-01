package transitWeatherProject.ui;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.io.PrintStream;
import java.sql.SQLException;
import java.util.List;
import transitWeatherProject.app.Application;
import transitWeatherProject.logic.domain.ParameterSpec;
import transitWeatherProject.logic.domain.PreparedQuery;
import transitWeatherProject.logic.domain.QueryEntry;
import transitWeatherProject.logic.domain.QueryResult;
import transitWeatherProject.logic.exceptions.ValueAboveMaximumException;
import transitWeatherProject.logic.exceptions.ValueBelowMinimumException;
import transitWeatherProject.logic.exceptions.ValueNotADateException;
import transitWeatherProject.logic.exceptions.ValueNotADecimalNumberException;
import transitWeatherProject.logic.exceptions.ValueNotATimeException;
import transitWeatherProject.logic.exceptions.ValueNotAWholeNumberException;
import transitWeatherProject.ui.exceptions.InputClosedException;
import transitWeatherProject.utils.Stopwatch;

/**
 * Picking a query from a menu, filling in its parameters and showing its result.
 * Each parameter starts at its default, which Enter keeps; a value that can't be
 * used is explained and asked for again, so it never reaches the database.
 */
final class QueryScreen {

    private final Application app;
    private final Prompter prompter;
    private final PrintStream out;

    QueryScreen(Application app, Prompter prompter, PrintStream out) {
        checkQueryScreen(app, prompter, out);
        this.app = app;
        this.prompter = prompter;
        this.out = out;
    }

    /**
     * @throws InputClosedException if the input ends
     */
    void show(String heading, List<QueryEntry> entries) throws IOException, InputClosedException {
        Preconditions.checkNotNull(heading, "QueryScreen.show: heading must not be null");
        Preconditions.checkNotNull(entries, "QueryScreen.show: entries must not be null");
        while (true) {
            out.println();
            out.println(heading);
            for (int i = 0; i < entries.size(); i++) {
                out.printf("  %2d. %s%n", i + 1, entries.get(i).title());
            }
            out.println("   0. Back");
            int choice = prompter.choose(entries.size());
            if (choice == 0) {
                return;
            }
            openAndRun(entries.get(choice - 1));
        }
    }

    private void openAndRun(QueryEntry entry) throws IOException, InputClosedException {
        PreparedQuery query;
        try {
            query = app.open(entry);
        } catch (SQLException e) {
            out.println("The database couldn't look up this query's defaults: " + e.getMessage());
            return;
        } catch (IOException e) {
            out.println("This query's definition couldn't be read: " + e.getMessage());
            return;
        }
        out.println();
        out.println(query.title());
        out.println(query.description());
        if (!query.parameters().isEmpty()) {
            out.println("Press Enter to keep the value in brackets.");
        }
        for (int i = 0; i < query.parameters().size(); i++) {
            query = enter(query, i);
        }
        run(query);
    }

    private PreparedQuery enter(PreparedQuery query, int index) throws IOException, InputClosedException {
        ParameterSpec parameter = query.parameters().get(index);
        while (true) {
            String input = prompter.ask(ParameterText.prompt(parameter, query.values().get(index)));
            if (input.isEmpty()) {
                return query;
            }
            try {
                return app.enter(query, index, input);
            } catch (ValueNotADateException e) {
                out.println("    That isn't a date. Write it as YYYY-MM-DD, e.g. 2023-01-31.");
            } catch (ValueNotATimeException e) {
                out.println("    That isn't a time. Write it as HH:MM or HH:MM:SS, e.g. 08:30.");
            } catch (ValueNotAWholeNumberException e) {
                out.println("    That isn't a whole number.");
            } catch (ValueNotADecimalNumberException e) {
                out.println("    That isn't a number.");
            } catch (ValueBelowMinimumException e) {
                out.println("    That's below the smallest allowed value, "
                        + parameter.minimum().map(ParameterText::value).orElse("") + ".");
            } catch (ValueAboveMaximumException e) {
                out.println("    That's above the largest allowed value, "
                        + parameter.maximum().map(ParameterText::value).orElse("") + ".");
            }
        }
    }

    private void run(PreparedQuery query) {
        out.println("Running query...");
        out.flush();
        Stopwatch stopwatch = Stopwatch.start();
        QueryResult result;
        try {
            result = app.run(query);
        } catch (SQLException e) {
            out.println("The database couldn't run the query: " + e.getMessage());
            return;
        }
        out.println();
        new ResultTable(out).print(result);
        out.printf("(%.1f s)%n", stopwatch.elapsedSeconds());
    }

    private static void checkQueryScreen(Application app, Prompter prompter, PrintStream out) {
        Preconditions.checkNotNull(app, "QueryScreen: app must not be null");
        Preconditions.checkNotNull(prompter, "QueryScreen: prompter must not be null");
        Preconditions.checkNotNull(out, "QueryScreen: out must not be null");
    }
}
