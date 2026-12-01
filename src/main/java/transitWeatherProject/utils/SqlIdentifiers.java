package transitWeatherProject.utils;

import java.util.List;
import java.util.stream.Collectors;

public final class SqlIdentifiers {

    private SqlIdentifiers() {
    }

    public static String quote(String identifier) {
        return '"' + identifier.replace("\"", "\"\"") + '"';
    }

    public static String quoteAll(List<String> identifiers) {
        return identifiers.stream().map(SqlIdentifiers::quote).collect(Collectors.joining(", "));
    }

    public static String literal(String value) {
        return "'" + value.replace("'", "''") + "'";
    }
}
