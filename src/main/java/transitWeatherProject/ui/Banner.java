package transitWeatherProject.ui;

import com.google.common.base.Preconditions;

import transitWeatherProject.app.Application;
import transitWeatherProject.logic.domain.DataPeriod;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The interface's header: the database's stages drawn as joints of a pipe, and what the database holds.
 */
final class Banner {

    /**
     * What the database does with its data, in order.
     */
    enum Stage {
        /**
         * Emptying every table.
         */
        DELETE("Delete"),
        /**
         * Reading the data folder's files into the tables.
         */
        LOAD("Load"),
        /**
         * Removing rows whose foreign keys point nowhere.
         */
        CHECK("Check"),
        /**
         * Building indexes and statistics.
         */
        INDEX("Index"),
        /**
         * Answering queries.
         */
        QUERY("Query");

        private final String label;

        // Names the stage.
        Stage(
            final String label
        ) {
            this.label = label;
        }
    }

    private static final String TITLE = "Transit & Weather Database";
    private static final String PLACE = "Winnipeg";
    private static final String INDENT = " ";
    private static final int PIPE_END = 2;

    private final Terminal terminal;
    private final String database;

    /**
     * Starts drawing headers for a database.
     *
     * @param terminal how the output is shown
     * @param database which database the interface works on
     */
    Banner(
        final Terminal terminal,
        final String database
    ) {
        checkBanner(
            terminal,
            database
        );

        this.terminal = terminal;
        this.database = database;
    }

    /**
     * Draws the whole header: the title, the pipe and the status line.
     *
     * @param status the status line
     * @return the header
     */
    String header(
        final String status
    ) {
        Preconditions.checkNotNull(
            status,
            "Banner.header: status must not be null"
        );

        final String title = INDENT + terminal.paint(TITLE, Terminal.BOLD)
            + " " + terminal.glyphs().dot() + " " + PLACE;
        return String.join(System.lineSeparator(), title, pipe(EnumSet.noneOf(Stage.class)), status);
    }

    /**
     * Draws the stages as joints of a pipe, with the active ones marked underneath.
     *
     * @param active the stages about to run, or none
     * @return the pipe
     */
    String pipe(
        final Set<Stage> active
    ) {
        Preconditions.checkNotNull(
            active,
            "Banner.pipe: active must not be null"
        );

        final Terminal.Glyphs glyphs = terminal.glyphs();
        final List<String> rims = new ArrayList<>();
        final List<String> labels = new ArrayList<>();
        final List<String> marks = new ArrayList<>();
        for (Stage stage : Stage.values()) {
            rims.add(glyphs.line().repeat(stage.label.length() + 2));
            labels.add(" " + label(stage, active) + " ");
            marks.add(" " + ((active.contains(stage)) ? "^" : " ").repeat(stage.label.length()) + " ");
        }

        final String end = glyphs.line().repeat(PIPE_END);
        final String inside = " ".repeat(PIPE_END);
        final List<String> lines = new ArrayList<>();
        lines.add(INDENT + end + glyphs.top() + String.join(glyphs.top(), rims) + glyphs.top() + end);
        lines.add(INDENT + inside + glyphs.wall() + String.join(glyphs.wall(), labels) + glyphs.wall());
        lines.add(
            INDENT + end + glyphs.bottom() + String.join(glyphs.bottom(), rims) + glyphs.bottom() + end
        );
        if (!active.isEmpty()) {
            lines.add((INDENT + " ".repeat(PIPE_END + 1) + String.join(" ", marks)).stripTrailing());
        }
        return String.join(System.lineSeparator(), lines);
    }

    /**
     * Draws the status line: which database this is and the period it has data for.
     *
     * @param app the application over the database
     * @return the status line, with the period highlighted if it couldn't be read
     */
    String status(
        final Application app
    ) {
        Preconditions.checkNotNull(
            app,
            "Banner.status: app must not be null"
        );

        String dates;
        try {
            final Optional<DataPeriod> period = app.dataPeriod();
            dates = period
                .map(found -> "Dates: " + found.first() + " to " + found.last())
                .orElse("Dates: none yet");
        } catch (SQLException e) {
            dates = terminal.paint("Dates: couldn't be read", Terminal.RED);
        }
        return INDENT + database + " " + terminal.glyphs().dot() + " " + dates;
    }

    // Checks that the terminal and the database's name are given.
    private static void checkBanner(
        final Terminal terminal,
        final String database
    ) {
        Preconditions.checkNotNull(
            terminal,
            "Banner: terminal must not be null"
        );
        Preconditions.checkNotNull(
            database,
            "Banner: database must not be null"
        );
    }

    // Styles a stage's name: all bold when none is active, else the active ones stand out.
    private String label(
        final Stage stage,
        final Set<Stage> active
    ) {
        final String label;
        if (active.isEmpty()) {
            label = terminal.paint(stage.label, Terminal.BOLD);
        } else if (active.contains(stage)) {
            label = terminal.paint(stage.label, Terminal.BOLD, Terminal.CYAN);
        } else {
            label = terminal.paint(stage.label, Terminal.DIM);
        }
        return label;
    }
}
