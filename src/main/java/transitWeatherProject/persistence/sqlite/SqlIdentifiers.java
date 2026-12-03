package transitWeatherProject.persistence.sqlite;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Names and text written for SQLite's SQL.
 */
final class SqlIdentifiers {

    // Prevents instantiation.
    private SqlIdentifiers() {
    }

    /**
     * Quotes a name.
     *
     * @param identifier the name
     * @return the quoted name
     */
    public static String quote(
        final String identifier
    ) {
        return '"' + identifier.replace("\"", "\"\"") + '"';
    }

    /**
     * Quotes several names and lists them.
     *
     * @param identifiers the names
     * @return the quoted names, separated by commas
     */
    public static String quoteAll(
        final List<String> identifiers
    ) {
        return identifiers.stream().map(SqlIdentifiers::quote).collect(Collectors.joining(", "));
    }

    /**
     * Writes text as a string literal.
     *
     * @param value the text
     * @return the string literal
     */
    public static String literal(
        final String value
    ) {
        return "'" + value.replace("'", "''") + "'";
    }
}
