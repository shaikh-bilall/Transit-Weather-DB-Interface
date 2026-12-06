package transitWeatherProject.ui;

import org.junit.jupiter.api.Test;

import transitWeatherProject.ui.Banner.Stage;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BannerTest {

    private static final String NEWLINE = System.lineSeparator();

    // Draws headers without colour, with box-drawing characters or plain ASCII.
    private static Banner banner(
        final boolean boxDrawing
    ) {
        return new Banner(new Terminal(false, false, boxDrawing), "SQLite TransitWeather.db");
    }

    // ---------- the pipe ----------

    @Test
    void drawsEveryStageAsAJointOfThePipe() {
        assertEquals(
            " ══╦════════╦══════╦═══════╦═══════╦═══════╦══" + NEWLINE
            + "   ║ Delete ║ Load ║ Check ║ Index ║ Query ║" + NEWLINE
            + " ══╩════════╩══════╩═══════╩═══════╩═══════╩══",
            banner(true).pipe(EnumSet.noneOf(Stage.class))
        );
    }

    @Test
    void marksTheActiveStagesUnderTheirNames() {
        final String pipe = banner(true).pipe(EnumSet.of(Stage.LOAD, Stage.CHECK, Stage.INDEX));

        assertTrue(pipe.endsWith(NEWLINE + "              ^^^^   ^^^^^   ^^^^^"), pipe);
    }

    @Test
    void fallsBackToAsciiWhereBoxesCantBeDrawn() {
        assertEquals(
            " ==+========+======+=======+=======+=======+==" + NEWLINE
            + "   | Delete | Load | Check | Index | Query |" + NEWLINE
            + " ==+========+======+=======+=======+=======+==",
            banner(false).pipe(EnumSet.noneOf(Stage.class))
        );
    }

    // ---------- the header ----------

    @Test
    void theHeaderHasTheTitleThePipeAndTheStatusLine() {
        final String header = banner(true).header(" status");

        assertTrue(
            header.startsWith(" Transit & Weather Database · Winnipeg" + NEWLINE + " ══╦"),
            header
        );
        assertTrue(header.endsWith(NEWLINE + " status"), header);
    }
}
