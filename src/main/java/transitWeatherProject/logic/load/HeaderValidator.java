package transitWeatherProject.logic.load;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.logic.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.logic.exceptions.UnknownCsvColumnException;
import transitWeatherProject.logic.load.csv.CsvReader;

import java.util.List;

/**
 * Checks that a CSV file's columns fit the table it loads into.
 */
final class HeaderValidator {

    // Prevents instantiation.
    private HeaderValidator() {
    }

    /**
     * Checks that a CSV file's columns fit a table.
     *
     * @param table the table the file loads into
     * @param csv   the file
     * @return the file's columns, in order
     * @throws UnknownCsvColumnException if the file names a column the table doesn't have
     * @throws MissingRequiredCsvColumnException if the file lacks a column the table requires
     */
    static List<String> validate(
        final TableSchema table,
        final CsvReader csv
    )
        throws UnknownCsvColumnException,
        MissingRequiredCsvColumnException
    {
        Preconditions.checkNotNull(
            table,
            "HeaderValidator.validate: table must not be null"
        );
        Preconditions.checkNotNull(
            csv,
            "HeaderValidator.validate: csv must not be null"
        );

        final List<String> header = csv.header();
        if (!table.columns.containsAll(header)) {
            throw new UnknownCsvColumnException();
        }
        if (!header.containsAll(table.required)) {
            throw new MissingRequiredCsvColumnException();
        }

        return header;
    }
}
