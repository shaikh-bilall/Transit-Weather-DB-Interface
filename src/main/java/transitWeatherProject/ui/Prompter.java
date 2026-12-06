package transitWeatherProject.ui;

import com.google.common.base.Preconditions;

import transitWeatherProject.ui.exceptions.InputClosedException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;

/**
 * Reads what the user types, one line per answer.
 */
final class Prompter {

    /**
     * The choice that goes back instead of picking an entry.
     */
    static final int BACK = 0;

    private static final int NOT_A_CHOICE = -1;
    private static final String YES = "yes";
    private static final String NO = "no";

    private final BufferedReader in;
    private final PrintStream out;
    private final Report report;

    /**
     * Starts reading answers.
     *
     * @param in       the user's input
     * @param out    the output prompts are written to
     * @param report where answers that can't be used are explained
     */
    Prompter(
        final BufferedReader in,
        final PrintStream out,
        final Report report
    ) {
        checkPrompter(
            in,
            out,
            report
        );

        this.in = in;
        this.out = out;
        this.report = report;
    }

    /**
     * Asks a question and reads the answer.
     *
     * @param prompt the question
     * @return the answer, without surrounding whitespace
     * @throws InputClosedException if the input has ended
     */
    String ask(
        final String prompt
    )
        throws IOException,
        InputClosedException
    {
        Preconditions.checkNotNull(
            prompt,
            "Prompter.ask: prompt must not be null"
        );

        out.print(prompt);
        out.flush();
        final String line = in.readLine();
        if (line == null) {
            out.println();
            throw new InputClosedException();
        }

        return line.strip();
    }

    /**
     * Asks for an entry of a numbered list until the answer is one of them, or nothing to go back.
     *
     * @param count how many entries the list has
     * @return the entry's number, from 1 to {@code count}, or {@link #BACK}
     * @throws InputClosedException if the input has ended
     */
    int pick(
        final int count
    )
        throws IOException,
        InputClosedException
    {
        Preconditions.checkArgument(
            count > 0,
            "Prompter.pick: count must be positive"
        );

        int choice;
        boolean valid;
        do {
            choice = number(ask("Choose 1-" + count + ", or press Enter to go back: "));
            valid = choice >= BACK && choice <= count;
            if (!valid) {
                report.mistake(
                    "Invalid choice",
                    "Enter a number from 1 to " + count + ", or press Enter to go back."
                );
            }
        } while (!valid);
        return choice;
    }

    /**
     * Warns what an action does, then asks whether to go ahead until the answer is yes or no.
     *
     * @param warning what the action does
     * @return {@code true} for yes
     * @throws InputClosedException if the input has ended
     */
    boolean confirm(
        final String warning
    )
        throws IOException,
        InputClosedException
    {
        Preconditions.checkNotNull(
            warning,
            "Prompter.confirm: warning must not be null"
        );

        out.println(warning);
        String answer;
        boolean valid;
        do {
            answer = ask("Continue? (" + YES + "/" + NO + "): ");
            valid = answer.equalsIgnoreCase(YES) || answer.equalsIgnoreCase(NO);
            if (!valid) {
                report.mistake("Invalid answer", "Type " + YES + " or " + NO + ".");
            }
        } while (!valid);
        return answer.equalsIgnoreCase(YES);
    }

    // Reads an answer as an entry's number, nothing as going back, and anything else as no entry.
    private static int number(
        final String answer
    ) {
        int number;
        if (answer.isEmpty()) {
            number = BACK;
        } else {
            try {
                number = Integer.parseInt(answer);
            } catch (NumberFormatException notANumber) {
                number = NOT_A_CHOICE;
            }
            if (number == BACK) {
                number = NOT_A_CHOICE;
            }
        }
        return number;
    }

    // Checks that the input, the output and the report are given.
    private static void checkPrompter(
        final BufferedReader in,
        final PrintStream out,
        final Report report
    ) {
        Preconditions.checkNotNull(
            in,
            "Prompter: in must not be null"
        );
        Preconditions.checkNotNull(
            out,
            "Prompter: out must not be null"
        );
        Preconditions.checkNotNull(
            report,
            "Prompter: report must not be null"
        );
    }
}
