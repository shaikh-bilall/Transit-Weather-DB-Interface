package transitWeatherProject.ui;

import com.google.common.base.Preconditions;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import transitWeatherProject.ui.exceptions.InputClosedException;

/**
 * Reads what the person types, one line per answer. An answer that isn't one of
 * those offered is explained at once and asked for again.
 */
final class Prompter {

    private static final int NOT_A_CHOICE = -1;

    private final BufferedReader in;
    private final PrintStream out;
    private final Messages messages;

    Prompter(BufferedReader in, PrintStream out, Messages messages) {
        checkPrompter(in, out, messages);
        this.in = in;
        this.out = out;
        this.messages = messages;
    }

    /**
     * @throws InputClosedException if the input has ended
     */
    String ask(String prompt) throws IOException, InputClosedException {
        Preconditions.checkNotNull(prompt, "Prompter.ask: prompt must not be null");
        out.print(prompt);
        out.flush();
        String line = in.readLine();
        if (line == null) {
            out.println();
            throw new InputClosedException();
        }
        return line.strip();
    }

    /**
     * @throws InputClosedException if the input has ended
     */
    int choose(int highest) throws IOException, InputClosedException {
        Preconditions.checkArgument(highest >= 0, "Prompter.choose: highest must not be negative");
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

    private static int number(String answer) {
        try {
            return Integer.parseInt(answer);
        } catch (NumberFormatException notANumber) {
            return NOT_A_CHOICE;
        }
    }

    /**
     * Only yes or no is an answer, in any letter case; anything else is asked again,
     * so a mistyped answer is never taken as either.
     *
     * @throws InputClosedException if the input has ended
     */
    boolean confirm(String question) throws IOException, InputClosedException {
        Preconditions.checkNotNull(question, "Prompter.confirm: question must not be null");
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

    private static void checkPrompter(BufferedReader in, PrintStream out, Messages messages) {
        Preconditions.checkNotNull(in, "Prompter: in must not be null");
        Preconditions.checkNotNull(out, "Prompter: out must not be null");
        Preconditions.checkNotNull(messages, "Prompter: messages must not be null");
    }
}
