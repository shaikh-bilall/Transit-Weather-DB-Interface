package transitWeatherProject.persistence.mssql;

import java.util.List;
import java.util.stream.Collectors;

final class MssqlIdentifiers {

    private MssqlIdentifiers() {
    }

    static String quote(String identifier) {
        return '[' + identifier.replace("]", "]]") + ']';
    }

    static String quoteAll(List<String> identifiers) {
        return identifiers.stream().map(MssqlIdentifiers::quote).collect(Collectors.joining(", "));
    }
}
