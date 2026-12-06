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

    // Reads the given typed input, writing prompts and errors where they're thrown away.
    private static Prompter typed(
        final String input
    ) {
        final PrintStream out = new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8);
        return new Prompter(new BufferedReader(new StringReader(input)), out, new Messages(out, false));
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
        final PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        final Prompter prompter = new Prompter(
            new BufferedReader(new StringReader("x\n")),
            out,
            new Messages(out, false)
        );

        prompter.ask("Destination: ");

        assertTrue(bytes.toString(StandardCharsets.UTF_8).contains("Destination: "));
    }

    // ---------- menu choices ----------

    @Test
    void acceptsEveryChoiceFromZeroToTheHighest()
        throws Exception
    {
        assertEquals(0, typed("0\n").choose(3));
        assertEquals(3, typed("3\n").choose(3));
    }

    @Test
    void asksAgainUntilTheAnswerIsOneOfTheChoices()
        throws Exception
    {
        assertEquals(2, typed("4\n-1\nabc\n\n2\n").choose(3));
    }

    @Test
    void anEndedInputHasNoChoice() {
        assertThrows(
            InputClosedException.class,
            () -> typed("9\n").choose(3)
        );
    }

    // ---------- yes or no ----------

    @Test
    void yesIsTrueAndNoIsFalse()
        throws Exception
    {
        assertTrue(typed("yes\n").confirm("Delete?"));
        assertFalse(typed("no\n").confirm("Delete?"));
    }

    @Test
    void asksAgainUntilTheAnswerIsYesOrNo()
        throws Exception
    {
        assertTrue(typed("y\nmaybe\n\nyes\n").confirm("Delete?"));
        assertFalse(typed("n\nno\n").confirm("Delete?"));
    }

    @Test
    void anEndedInputHasNoConfirmation() {
        assertThrows(
            InputClosedException.class,
            () -> typed("maybe\n").confirm("Delete?")
        );
    }
}
