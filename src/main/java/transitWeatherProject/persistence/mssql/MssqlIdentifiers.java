package transitWeatherProject.persistence.mssql;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Names written for SQL Server's SQL.
 */
final class MssqlIdentifiers {

    // Prevents instantiation.
    private MssqlIdentifiers() {
    }

    /**
     * Quotes a name.
     *
     * @param identifier the name
     * @return the quoted name
     */
    static String quote(
        final String identifier
    ) {
        return '[' + identifier.replace("]", "]]") + ']';
    }

    /**
     * Quotes several names and lists them.
     *
     * @param identifiers the names
     * @return the quoted names, separated by commas
     */
    static String quoteAll(
        final List<String> identifiers
    ) {
        return identifiers.stream().map(MssqlIdentifiers::quote).collect(Collectors.joining(", "));
    }
}
