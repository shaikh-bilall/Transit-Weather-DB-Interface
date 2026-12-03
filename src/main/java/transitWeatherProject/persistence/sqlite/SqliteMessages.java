package transitWeatherProject.persistence.sqlite;

import java.sql.SQLException;

/**
 * The messages of SQLite's errors.
 */
final class SqliteMessages {

    // Prevents instantiation.
    private SqliteMessages() {
    }

    /**
     * Returns SQLite's own message for an error, without the driver's additions.
     *
     * @param e the error
     * @return the message
     */
    public static String withoutDriverPrefix(
        final SQLException e
    ) {
        // fixme: relies on the sqlite-jdbc driver's message layout,
        // "[CODE] description (SQLite's own message)", which a driver upgrade can change
        final String message = String.valueOf(e.getMessage());
        final int codeEnd = (message.startsWith("[")) ? message.indexOf(']') : -1;
        final int detailStart = message.indexOf(" (", Math.max(codeEnd, 0));

        final String withoutPrefix;
        if (
            codeEnd >= 0 &&
            detailStart >= 0 &&
            message.endsWith(")")
        ) {
            withoutPrefix = message.substring(detailStart + 2, message.length() - 1);
        } else {
            withoutPrefix = message;
        }
        return withoutPrefix;
    }
}
