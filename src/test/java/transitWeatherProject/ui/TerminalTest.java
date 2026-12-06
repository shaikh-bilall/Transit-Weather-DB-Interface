package transitWeatherProject.ui;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

class TerminalTest {

    // ---------- colour ----------

    @Test
    void stylesTextWhenColourIsOn() {
        assertEquals(
            Terminal.BOLD + Terminal.RED + "Failure" + Terminal.RESET,
            new Terminal(true, true, true).paint("Failure", Terminal.BOLD, Terminal.RED)
        );
    }

    @Test
    void leavesTextPlainWhenColourIsOff() {
        assertEquals("Failure", new Terminal(true, false, true).paint("Failure", Terminal.RED));
    }

    @Test
    void anOutputThatIsntTheTerminalIsPlainAndUnwatched() {
        final PrintStream out = new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8);
        final Terminal terminal = Terminal.forOutput(out);

        assertEquals("Failure", terminal.paint("Failure", Terminal.RED));
        assertFalse(terminal.interactive());
    }

    // ---------- box drawing ----------

    @Test
    void drawsBoxesWhenTheOutputCanShowThem() {
        final PrintStream out = new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8);

        assertSame(Terminal.Glyphs.BOX, Terminal.forOutput(out).glyphs());
    }

    @Test
    void fallsBackToAsciiWhenTheOutputCantShowBoxes() {
        final PrintStream out = new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.US_ASCII);

        assertSame(Terminal.Glyphs.ASCII, Terminal.forOutput(out).glyphs());
    }
}
