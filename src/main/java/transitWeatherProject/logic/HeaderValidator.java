package transitWeatherProject.logic;

import com.google.common.base.Preconditions;
import java.util.List;
import transitWeatherProject.csv.CsvReader;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.logic.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.logic.exceptions.UnknownCsvColumnException;

final class HeaderValidator {

    private HeaderValidator() {
    }

    static List<String> validate(TableSchema table, CsvReader csv)
            throws UnknownCsvColumnException, MissingRequiredCsvColumnException {
        Preconditions.checkNotNull(table, "HeaderValidator.validate: table must not be null");
        Preconditions.checkNotNull(csv, "HeaderValidator.validate: csv must not be null");
        List<String> header = csv.header();
        if (!table.columns.containsAll(header)) {
            throw new UnknownCsvColumnException();
        }
        if (!header.containsAll(table.required)) {
            throw new MissingRequiredCsvColumnException();
        }
        return header;
    }
}
