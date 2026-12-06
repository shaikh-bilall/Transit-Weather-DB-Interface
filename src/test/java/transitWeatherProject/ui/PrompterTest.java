package transitWeatherProject.ui;

import org.junit.jupiter.api.Test;

import transitWeatherProject.ui.exceptions.InputClosedException;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PrompterTest {

    // Reads the given typed input, writing prompts and explanations where they're thrown away.
    private static Prompter typed(
        final String input
    ) {
        return typed(input, new ByteArrayOutputStream());
    }

    // Reads the given typed input, writing prompts and explanations as plain text into the given bytes.
    private static Prompter typed(
        final String input,
        final ByteArrayOutputStream bytes
    ) {
        final PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        final Report report = new Report(out, new Terminal(false, false, true));
        return new Prompter(new BufferedReader(new StringReader(input)), out, report);
    }

    // ---------- answers ----------

    @Test
    void readsAnAnswerWithoutSurroundingWhitespace()
        throws Exception
    {
        assertEquals("Downtown", typed("  Downtown \n").ask("Destination: "));
    }

    @Test
    void readsOneAnswerPerLine()
        throws Exception
    {
        final Prompter prompter = typed("first\nsecond\n");

        assertEquals("first", prompter.ask("? "));
        assertEquals("second", prompter.ask("? "));
    }

    @Test
    void anEndedInputHasNoAnswer() {
        assertThrows(
            InputClosedException.class,
            () -> typed("").ask("? ")
        );
    }

    @Test
    void writesThePrompt()
        throws Exception
    {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        typed("x\n", bytes).ask("Destination: ");

        assertTrue(bytes.toString(StandardCharsets.UTF_8).contains("Destination: "));
    }

    // ---------- picking from a list ----------

    @Test
    void acceptsEveryEntryFromOneToTheCount()
        throws Exception
    {
        assertEquals(1, typed("1\n").pick(3));
        assertEquals(3, typed("3\n").pick(3));
    }

    @Test
    void nothingTypedGoesBack()
        throws Exception
    {
        assertEquals(Prompter.BACK, typed("\n").pick(3));
    }

    @Test
    void asksAgainUntilTheAnswerIsAnEntryOrNothing()
        throws Exception
    {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        assertEquals(2, typed("4\n0\n-1\nabc\n2\n", bytes).pick(3));
        assertTrue(
            bytes.toString(StandardCharsets.UTF_8).contains(
                "  Invalid choice: Enter a number from 1 to 3, or press Enter to go back."
            )
        );
    }

    @Test
    void anEndedInputHasNoPick() {
        assertThrows(
            InputClosedException.class,
            () -> typed("9\n").pick(3)
        );
    }

    // ---------- yes or no ----------

    @Test
    void showsTheWarningBeforeAsking()
        throws Exception
    {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        typed("yes\n", bytes).confirm("This deletes every row.");

        final String output = bytes.toString(StandardCharsets.UTF_8);
        assertTrue(
            output.startsWith("This deletes every row." + System.lineSeparator() + "Continue?"),
            output
        );
    }

    @Test
    void yesIsTrueAndNoIsFalse()
        throws Exception
    {
        assertTrue(typed("yes\n").confirm("Delete?"));
        assertFalse(typed("NO\n").confirm("Delete?"));
    }

    @Test
    void asksAgainUntilTheAnswerIsYesOrNo()
        throws Exception
    {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        assertTrue(typed("y\nmaybe\n\nyes\n", bytes).confirm("Delete?"));
        assertFalse(typed("n\nno\n").confirm("Delete?"));
        assertTrue(bytes.toString(StandardCharsets.UTF_8).contains("  Invalid answer: Type yes or no."));
    }

    @Test
    void anEndedInputHasNoConfirmation() {
        assertThrows(
            InputClosedException.class,
            () -> typed("maybe\n").confirm("Delete?")
        );
    }
}
