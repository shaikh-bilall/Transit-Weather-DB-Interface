package transitWeatherProject.ui;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessagesTest {

    private static final int ROOM = Messages.MAX_LENGTH - Messages.INDENT.length();

    // ---------- one line ----------

    @Test
    void aShortMessageStaysAsItIs() {
        assertEquals("That isn't a date.", Messages.oneLine("That isn't a date."));
    }

    @Test
    void aMessageOverSeveralLinesIsJoinedIntoOne() {
        final String line = Messages.oneLine("The database said:\nsomething\r\nwent wrong");

        assertFalse(line.contains("\n"), line);
        assertFalse(line.contains("\r"), line);
        assertTrue(line.contains("The database said:") && line.contains("went wrong"), line);
    }

    @Test
    void aLongMessageFitsAfterTheIndent() {
        assertTrue(Messages.oneLine("x".repeat(ROOM * 2)).length() <= ROOM);
    }

    @Test
    void aMessageThatJustFitsIsKeptWhole() {
        final String message = "x".repeat(ROOM);

        assertEquals(message, Messages.oneLine(message));
    }

    // ---------- writing ----------

    @Test
    void writesEachErrorOnItsOwnIndentedLine() {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        final Messages messages = new Messages(new PrintStream(bytes, true, StandardCharsets.UTF_8), false);

        messages.error("First.");
        messages.error("Second.");

        assertEquals(
            Messages.INDENT + "First." + System.lineSeparator()
            + Messages.INDENT + "Second." + System.lineSeparator(),
            bytes.toString(StandardCharsets.UTF_8)
        );
    }
}
