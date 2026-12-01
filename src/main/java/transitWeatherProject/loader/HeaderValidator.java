package transitWeatherProject.loader;

import java.util.Collection;
import java.util.List;
import transitWeatherProject.csv.CsvReader;
import transitWeatherProject.exceptions.LoadException;
import transitWeatherProject.schema.TableSchema;

final class HeaderValidator {

    private HeaderValidator() {
    }

    static List<String> validate(TableSchema table, CsvReader csv) {
        List<String> header = csv.header();
        List<String> unknown = notIn(header, table.columns);
        List<String> missing = notIn(table.required, header);
        if (!unknown.isEmpty() || !missing.isEmpty()) {
            throw new LoadException(mismatchMessage(table, csv, unknown, missing));
        }
        return header;
    }

    private static List<String> notIn(Collection<String> columns, Collection<String> allowed) {
        return columns.stream().filter(column -> !allowed.contains(column)).toList();
    }

    private static String mismatchMessage(TableSchema table, CsvReader csv, List<String> unknown,
                                          List<String> missing) {
        return csv.path().getFileName() + " doesn't match table " + table.name
                + (unknown.isEmpty() ? "" : "; unknown columns " + unknown)
                + (missing.isEmpty() ? "" : "; missing required columns " + missing)
                + ". Table columns: " + table.columns;
    }
}
