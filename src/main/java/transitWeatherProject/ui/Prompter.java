package transitWeatherProject.ui;

import com.google.common.base.Preconditions;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import transitWeatherProject.ui.exceptions.InputClosedException;

/**
 * Reads what the person types, one line per answer. A menu choice is asked again
 * until it's one of the numbers shown.
 */
final class Prompter {

    private final BufferedReader in;
    private final PrintStream out;

    Prompter(BufferedReader in, PrintStream out) {
        checkPrompter(in, out);
        this.in = in;
        this.out = out;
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
        while (true) {
            int choice = number(ask("Choose 0-" + highest + ": "));
            if (choice >= 0 && choice <= highest) {
                return choice;
            }
            out.println("Enter one of the numbers in the menu.");
        }
    }

    private static int number(String answer) {
        try {
            return Integer.parseInt(answer);
        } catch (NumberFormatException notANumber) {
            return -1;
        }
    }

    /**
     * @throws InputClosedException if the input has ended
     */
    boolean confirm(String question) throws IOException, InputClosedException {
        Preconditions.checkNotNull(question, "Prompter.confirm: question must not be null");
        return ask(question + " Type yes to continue: ").equalsIgnoreCase("yes");
    }

    private static void checkPrompter(BufferedReader in, PrintStream out) {
        Preconditions.checkNotNull(in, "Prompter: in must not be null");
        Preconditions.checkNotNull(out, "Prompter: out must not be null");
    }
}
