package transitWeatherProject.persistence.sqlite;

import java.sql.SQLException;

final class SqliteMessages {

    private SqliteMessages() {
    }

    /**
     * Note: relies on the sqlite-jdbc driver's message layout,
     * "[CODE] description (SQLite's own message)", which a driver upgrade can change.
     */
    public static String withoutDriverPrefix(SQLException e) {
        String message = String.valueOf(e.getMessage());
        int codeEnd = message.startsWith("[") ? message.indexOf(']') : -1;
        int detailStart = message.indexOf(" (", Math.max(codeEnd, 0));
        if (codeEnd >= 0 && detailStart >= 0 && message.endsWith(")")) {
            return message.substring(detailStart + 2, message.length() - 1);
        }
        return message;
    }
}
