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

/**
 * Picking a query from a menu, filling in its parameters and showing its result.
 * Each parameter starts at its default, which Enter keeps. A value that can't be
 * used, including one that can only match nothing, is explained as soon as it's
 * entered and asked for again, so it never reaches the query.
 */
final class QueryScreen {

    /** A value not in the data lists the choices when there are at most this many. */
    private static final int CHOICES_SHOWN = 6;

    private final Application app;
    private final Prompter prompter;
    private final PrintStream out;
    private final Messages messages;

    QueryScreen(Application app, Prompter prompter, PrintStream out, Messages messages) {
        checkQueryScreen(app, prompter, out, messages);
        this.app = app;
        this.prompter = prompter;
        this.out = out;
        this.messages = messages;
    }

    /**
     * @throws InputClosedException if the input ends
     */
    void show(String heading, List<QueryEntry> entries) throws IOException, InputClosedException {
        Preconditions.checkNotNull(heading, "QueryScreen.show: heading must not be null");
        Preconditions.checkNotNull(entries, "QueryScreen.show: entries must not be null");
        int choice;
        do {
            out.println();
            out.println(heading);
            for (int i = 0; i < entries.size(); i++) {
                out.printf("  %2d. %s%n", i + 1, entries.get(i).title());
            }
            out.println("   0. Back");
            choice = prompter.choose(entries.size());
            if (choice != 0) {
                openAndRun(entries.get(choice - 1));
            }
        } while (choice != 0);
    }

    private void openAndRun(QueryEntry entry) throws IOException, InputClosedException {
        PreparedQuery query;
        try {
            query = app.open(entry);
        } catch (SQLException e) {
            messages.error("The database couldn't look up this query's defaults: " + e.getMessage());
            return;
        } catch (IOException e) {
            messages.error("This query's definition couldn't be read: " + e.getMessage());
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

    /**
     * Asks for one parameter until the answer can be used: Enter keeps the value
     * shown, and anything else is checked as soon as it's typed.
     */
    private PreparedQuery enter(PreparedQuery query, int index) throws IOException, InputClosedException {
        ParameterSpec parameter = query.parameters().get(index);
        PreparedQuery entered = null;
        do {
            String input = prompter.ask(ParameterText.prompt(parameter, query.values().get(index)));
            if (input.isEmpty()) {
                entered = query;
            } else {
                try {
                    entered = app.enter(query, index, input);
                } catch (SQLException | ValueNotADateException | ValueNotATimeException
                         | ValueNotAWholeNumberException | ValueNotADecimalNumberException
                         | ValueBelowMinimumException | ValueAboveMaximumException
                         | StartDateAfterEndDateException | EndDateBeforeStartDateException
                         | ValueNotInDataException | StartDateAfterDataException
                         | EndDateBeforeDataException e) {
                    messages.error(problem(e, query, parameter, input));
                }
            }
        } while (entered == null);
        return entered;
    }

    /** Why a value typed for a parameter can't be used, and what to enter instead. */
    private String problem(Exception refusal, PreparedQuery query, ParameterSpec parameter, String input) {
        return switch (refusal) {
            case ValueNotADateException _ -> "That isn't a date. Write it as YYYY-MM-DD, e.g. 2023-01-31.";
            case ValueNotATimeException _ -> "That isn't a time. Write it as HH:MM or HH:MM:SS, e.g. 08:30.";
            case ValueNotAWholeNumberException _ -> "That isn't a whole number.";
            case ValueNotADecimalNumberException _ -> "That isn't a number.";
            case ValueBelowMinimumException _ -> "That's below the smallest allowed value, "
                    + parameter.minimum().map(ParameterText::value).orElse("") + ".";
            case ValueAboveMaximumException _ -> "That's above the largest allowed value, "
                    + parameter.maximum().map(ParameterText::value).orElse("") + ".";
            case StartDateAfterEndDateException _ -> "That's after the last date, " + otherDate(query, "EndDate")
                    + ". Enter a date on or before it.";
            case EndDateBeforeStartDateException _ -> "That's before the first date, "
                    + otherDate(query, "StartDate") + ". Enter a date on or after it.";
            case StartDateAfterDataException _ -> "The data ends on " + dataEnd(parameter, true)
                    + ". Enter a date on or before it.";
            case EndDateBeforeDataException _ -> "The data starts on " + dataEnd(parameter, false)
                    + ". Enter a date on or after it.";
            case ValueNotInDataException _ -> "\"" + input + "\" isn't in the data. " + choices(parameter);
            default -> "The database couldn't check that value: " + refusal.getMessage();
        };
    }

    private String choices(ParameterSpec parameter) {
        try {
            List<String> values = app.knownValues(parameter, CHOICES_SHOWN + 1);
            if (!values.isEmpty() && values.size() <= CHOICES_SHOWN) {
                return "Choose one of: " + String.join(", ", values) + ".";
            }
        } catch (SQLException e) {
            // The choices are only a hint; the message stands without them.
        }
        return "Check the spelling, or leave it blank for any.";
    }

    private String dataEnd(ParameterSpec parameter, boolean last) {
        try {
            return ParameterText.value(app.dataEnd(parameter, last));
        } catch (SQLException e) {
            return last ? "earlier" : "later";
        }
    }

    private static String otherDate(PreparedQuery query, String name) {
        for (int i = 0; i < query.parameters().size(); i++) {
            if (query.parameters().get(i).name().equals(name)) {
                return ParameterText.value(query.values().get(i));
            }
        }
        return "";
    }

    private void run(PreparedQuery query) {
        out.println("Running query...");
        out.flush();
        Stopwatch stopwatch = Stopwatch.start();
        QueryResult result;
        try {
            result = app.run(query);
        } catch (SQLException e) {
            messages.error("The database couldn't run the query: " + e.getMessage());
            return;
        }
        out.println();
        new ResultTable(out).print(result);
        out.printf("(%.1f s)%n", stopwatch.elapsedSeconds());
    }

    private static void checkQueryScreen(Application app, Prompter prompter, PrintStream out, Messages messages) {
        Preconditions.checkNotNull(app, "QueryScreen: app must not be null");
        Preconditions.checkNotNull(prompter, "QueryScreen: prompter must not be null");
        Preconditions.checkNotNull(out, "QueryScreen: out must not be null");
        Preconditions.checkNotNull(messages, "QueryScreen: messages must not be null");
    }
}
