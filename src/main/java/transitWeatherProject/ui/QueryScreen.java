package transitWeatherProject.ui;

import com.google.common.base.Preconditions;

import transitWeatherProject.app.Application;
import transitWeatherProject.logic.domain.ParameterSpec;
import transitWeatherProject.logic.domain.PreparedQuery;
import transitWeatherProject.logic.domain.QueryEntry;
import transitWeatherProject.logic.domain.QueryResult;
import transitWeatherProject.logic.exceptions.EndDateBeforeDataException;
import transitWeatherProject.logic.exceptions.EndDateBeforeStartDateException;
import transitWeatherProject.logic.exceptions.StartDateAfterDataException;
import transitWeatherProject.logic.exceptions.StartDateAfterEndDateException;
import transitWeatherProject.logic.exceptions.ValueAboveMaximumException;
import transitWeatherProject.logic.exceptions.ValueBelowMinimumException;
import transitWeatherProject.logic.exceptions.ValueNotADateException;
import transitWeatherProject.logic.exceptions.ValueNotADecimalNumberException;
import transitWeatherProject.logic.exceptions.ValueNotATimeException;
import transitWeatherProject.logic.exceptions.ValueNotAWholeNumberException;
import transitWeatherProject.logic.exceptions.ValueNotInDataException;
import transitWeatherProject.ui.exceptions.InputClosedException;
import transitWeatherProject.utils.Stopwatch;

import java.io.IOException;
import java.io.PrintStream;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;

/**
 * Picking a query from a menu, filling in its parameters and showing its result.
 */
final class QueryScreen {

    // The most values listed when a typed value isn't in the data.
    private static final int CHOICES_SHOWN = 6;
    private static final String OPERATION = "Query";

    private final Application app;
    private final Prompter prompter;
    private final PrintStream out;
    private final Report report;
    private final Terminal terminal;

    /**
     * Starts the screen over an application.
     *
     * @param app      the application
     * @param prompter what reads the user's answers
     * @param out      the output
     * @param report   where the outcome of each query is reported
     */
    QueryScreen(
        final Application app,
        final Prompter prompter,
        final PrintStream out,
        final Report report
    ) {
        checkQueryScreen(
            app,
            prompter,
            out,
            report
        );

        this.app = app;
        this.prompter = prompter;
        this.out = out;
        this.report = report;
        this.terminal = report.terminal();
    }

    /**
     * Shows a menu of queries until the user goes back, running each one they pick.
     *
     * @param heading the menu's heading
     * @param entries the queries on the menu
     * @throws InputClosedException if the input ends
     */
    void show(
        final String heading,
        final List<QueryEntry> entries
    )
        throws IOException,
        InputClosedException
    {
        Preconditions.checkNotNull(
            heading,
            "QueryScreen.show: heading must not be null"
        );
        Preconditions.checkNotNull(
            entries,
            "QueryScreen.show: entries must not be null"
        );

        int choice;
        do {
            out.println();
            out.println(" " + terminal.paint(heading, Terminal.BOLD));
            for (int i = 0; i < entries.size(); i++) {
                out.printf("  %2d. %s%n", i + 1, entries.get(i).title());
            }
            choice = prompter.pick(entries.size());
            if (choice != Prompter.BACK) {
                openAndRun(entries.get(choice - 1));
            }
        } while (choice != Prompter.BACK);
    }

    // Checks that the application, prompter, output and report are given.
    private static void checkQueryScreen(
        final Application app,
        final Prompter prompter,
        final PrintStream out,
        final Report report
    ) {
        Preconditions.checkNotNull(
            app,
            "QueryScreen: app must not be null"
        );
        Preconditions.checkNotNull(
            prompter,
            "QueryScreen: prompter must not be null"
        );
        Preconditions.checkNotNull(
            out,
            "QueryScreen: out must not be null"
        );
        Preconditions.checkNotNull(
            report,
            "QueryScreen: report must not be null"
        );
    }

    // Opens a query, asks for each of its parameters, and runs it.
    private void openAndRun(
        final QueryEntry entry
    )
        throws IOException,
        InputClosedException
    {
        PreparedQuery query = null;
        try {
            query = app.open(entry);
        } catch (SQLException e) {
            report.failure(
                OPERATION,
                "The database couldn't look up this query's defaults: " + e.getMessage()
            );
        } catch (IOException e) {
            report.failure(OPERATION, "This query's definition couldn't be read: " + e.getMessage());
        }

        if (query != null) {
            out.println();
            out.println(" " + terminal.paint(query.title(), Terminal.BOLD));
            out.println(" " + terminal.paint(query.description(), Terminal.DIM));
            if (!query.parameters().isEmpty()) {
                out.println(" Press Enter to keep the value in brackets.");
            }
            for (int i = 0; i < query.parameters().size(); i++) {
                query = enter(query, i);
            }
            run(query);
        }
    }

    // Asks for one parameter until the answer can be used.
    private PreparedQuery enter(
        final PreparedQuery query,
        final int index
    )
        throws IOException,
        InputClosedException
    {
        final ParameterSpec parameter = query.parameters().get(index);
        PreparedQuery entered = null;
        do {
            final String input = prompter.ask(ParameterText.prompt(parameter, query.values().get(index)));
            if (input.isEmpty()) {
                entered = query;
            } else {
                try {
                    entered = app.enter(query, index, input);
                } catch (
                    SQLException |
                    ValueNotADateException |
                    ValueNotATimeException |
                    ValueNotAWholeNumberException |
                    ValueNotADecimalNumberException |
                    ValueBelowMinimumException |
                    ValueAboveMaximumException |
                    StartDateAfterEndDateException |
                    EndDateBeforeStartDateException |
                    ValueNotInDataException |
                    StartDateAfterDataException |
                    EndDateBeforeDataException e
                ) {
                    report.mistake(invalid(parameter), problem(e, query, parameter, input));
                }
            }
        } while (entered == null);
        return entered;
    }

    // Explains why a value typed for a parameter can't be used, and what to enter instead.
    private String problem(
        final Exception refusal,
        final PreparedQuery query,
        final ParameterSpec parameter,
        final String input
    ) {
        return switch (refusal) {
            case ValueNotADateException _ -> "That isn't a date. Write it as YYYY-MM-DD, e.g. 2023-01-31.";
            case ValueNotATimeException _ -> "That isn't a time. Write it as HH:MM or HH:MM:SS, e.g. 08:30.";
            case ValueNotAWholeNumberException _ -> "That isn't a whole number.";
            case ValueNotADecimalNumberException _ -> "That isn't a number.";
            case ValueBelowMinimumException _ -> "That's below the smallest allowed value, "
                + parameter.minimum().map(ParameterText::value).orElse("") + ".";
            case ValueAboveMaximumException _ -> "That's above the largest allowed value, "
                + parameter.maximum().map(ParameterText::value).orElse("") + ".";
            case StartDateAfterEndDateException _ -> "That's after the last date, "
                + otherDate(query, "EndDate") + ". Enter a date on or before it.";
            case EndDateBeforeStartDateException _ -> "That's before the first date, "
                + otherDate(query, "StartDate") + ". Enter a date on or after it.";
            case StartDateAfterDataException _ -> "The data ends on "
                + dataEnd(parameter, true) + ". Enter a date on or before it.";
            case EndDateBeforeDataException _ -> "The data starts on "
                + dataEnd(parameter, false) + ". Enter a date on or after it.";
            case ValueNotInDataException _ -> "\"" + input + "\" isn't in the data. " + choices(parameter);
            default -> "The database couldn't check that value: " + refusal.getMessage();
        };
    }

    // Names what was typed wrongly, after the parameter it was typed for.
    private static String invalid(
        final ParameterSpec parameter
    ) {
        final String label = parameter.label();
        return "Invalid " + label.substring(0, 1).toLowerCase(Locale.ROOT) + label.substring(1);
    }

    // Suggests what to enter for a text value that isn't in the data.
    private String choices(
        final ParameterSpec parameter
    ) {
        String choices = "Check the spelling, or leave it blank for any.";
        try {
            final List<String> values = app.knownValues(parameter, CHOICES_SHOWN + 1);
            if (
                !values.isEmpty() &&
                values.size() <= CHOICES_SHOWN
            ) {
                choices = "Choose one of: " + String.join(", ", values) + ".";
            }
        } catch (SQLException e) {
            // The choices are only a hint; the message stands without them.
        }
        return choices;
    }

    // Returns the first or last date in the data, as it's shown.
    private String dataEnd(
        final ParameterSpec parameter,
        final boolean last
    ) {
        String dataEnd;
        try {
            dataEnd = ParameterText.value(app.dataEnd(parameter, last));
        } catch (SQLException e) {
            dataEnd = (last) ? "earlier" : "later";
        }
        return dataEnd;
    }

    // Returns the current value of the query's other date, as it's shown.
    private static String otherDate(
        final PreparedQuery query,
        final String name
    ) {
        String otherDate = "";
        boolean found = false;
        int i = 0;
        while (
            !found &&
            i < query.parameters().size()
        ) {
            if (query.parameters().get(i).name().equals(name)) {
                otherDate = ParameterText.value(query.values().get(i));
                found = true;
            }
            i++;
        }
        return otherDate;
    }

    // Runs a query and shows its result, how many rows it has and how long it took.
    private void run(
        final PreparedQuery query
    ) {
        report.progress("Running query...");
        final Stopwatch stopwatch = Stopwatch.start();

        QueryResult result = null;
        try {
            result = app.run(query);
        } catch (SQLException e) {
            report.failure(OPERATION, "The database couldn't run the query: " + e.getMessage());
        }

        if (result != null) {
            report.clearProgress();
            new ResultTable(out, terminal).print(result);
            report.success(OPERATION, summary(result, stopwatch.elapsedSeconds()));
        }
    }

    // Says how many rows a result has, whether more match, and how long it took.
    private static String summary(
        final QueryResult result,
        final double seconds
    ) {
        final int rows = result.rows().size();
        final String summary;
        if (rows == 0) {
            summary = String.format("no rows match (%.1f s).", seconds);
        } else if (result.moreRows()) {
            summary = String.format(
                "showing the first %d rows (%.1f s); more rows match,"
                + " so change the parameters to narrow the result.",
                rows,
                seconds
            );
        } else {
            summary = String.format("%d row%s (%.1f s).", rows, (rows == 1) ? "" : "s", seconds);
        }
        return summary;
    }
}
