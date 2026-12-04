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

    private static final int NOT_A_CHOICE = -1;

    private final BufferedReader in;
    private final PrintStream out;
    private final Messages messages;

    /**
     * Starts reading answers.
     *
     * @param in       the user's input
     * @param out      the output prompts are written to
     * @param messages the output errors are written to
     */
    Prompter(
        final BufferedReader in,
        final PrintStream out,
        final Messages messages
    ) {
        checkPrompter(
            in,
            out,
            messages
        );

        this.in = in;
        this.out = out;
        this.messages = messages;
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
     * Asks for a menu choice until the answer is one of the choices.
     *
     * @param highest the highest choice
     * @return the choice, from 0 to {@code highest}
     * @throws InputClosedException if the input has ended
     */
    int choose(
        final int highest
    )
        throws IOException,
        InputClosedException
    {
        Preconditions.checkArgument(
            highest >= 0,
            "Prompter.choose: highest must not be negative"
        );

        int choice;
        boolean valid;
        do {
            choice = number(ask("Choose 0-" + highest + ": "));
            valid = choice >= 0 && choice <= highest;
            if (!valid) {
                messages.error("That isn't one of the choices. Enter a number from 0 to " + highest + ".");
            }
        } while (!valid);
        return choice;
    }

    /**
     * Asks a yes-or-no question until the answer is yes or no.
     *
     * @param question the question
     * @return {@code true} for yes
     * @throws InputClosedException if the input has ended
     */
    boolean confirm(
        final String question
    )
        throws IOException,
        InputClosedException
    {
        Preconditions.checkNotNull(
            question,
            "Prompter.confirm: question must not be null"
        );

        String answer;
        boolean valid;
        do {
            answer = ask(question + " Continue? (yes/no): ");
            valid = answer.equalsIgnoreCase("yes") || answer.equalsIgnoreCase("no");
            if (!valid) {
                messages.error("Type yes or no.");
            }
        } while (!valid);
        return answer.equalsIgnoreCase("yes");
    }

    // Reads an answer as a menu choice, or as no choice if it isn't a number.
    private static int number(
        final String answer
    ) {
        int number;
        try {
            number = Integer.parseInt(answer);
        } catch (NumberFormatException notANumber) {
            number = NOT_A_CHOICE;
        }
        return number;
    }

    // Checks that the input and both outputs are given.
    private static void checkPrompter(
        final BufferedReader in,
        final PrintStream out,
        final Messages messages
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
            messages,
            "Prompter: messages must not be null"
        );
    }
}
