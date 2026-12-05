package transitWeatherProject.logic.load;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import transitWeatherProject.logic.domain.TableColumns;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.logic.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.logic.exceptions.UnknownCsvColumnException;
import transitWeatherProject.logic.load.csv.CsvReader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HeaderValidatorTest {

    // Columns A, B and C, of which A and B must have a value.
    private static final TableSchema TABLE = new TableSchema(
        "T",
        new TableColumns(List.of("A", "B", "C"), Set.of("A", "B"), List.of("A")),
        List.of()
    );

    @TempDir
    Path dir;

    // Opens a CSV file with the given header and no rows.
    private CsvReader csvWithHeader(
        final String header
    )
        throws Exception
    {
        final Path file = dir.resolve("T.csv");
        Files.writeString(file, header + "\n");
        return new CsvReader(file);
    }

    // ---------- headers that fit ----------

    // name, header, expected columns
    static Stream<Arguments> fittingHeaders() {
        return Stream.of(
            Arguments.of("every column", "A,B,C", List.of("A", "B", "C")),
            Arguments.of("only the required columns", "A,B", List.of("A", "B")),
            Arguments.of("columns in another order", "C,B,A", List.of("C", "B", "A"))
        );
    }

    @ParameterizedTest(name = "accepts {0}")
    @MethodSource("fittingHeaders")
    void returnsTheFilesColumnsInOrder(
        final String name,
        final String header,
        final List<String> expected
    )
        throws Exception
    {
        try (CsvReader csv = csvWithHeader(header)) {
            assertEquals(expected, HeaderValidator.validate(TABLE, csv));
        }
    }

    // ---------- headers that don't fit ----------

    // name, header, expected exception
    static Stream<Arguments> badHeaders() {
        return Stream.of(
            Arguments.of("a column the table doesn't have", "A,B,D", UnknownCsvColumnException.class),
            Arguments.of("a missing required column", "A,C", MissingRequiredCsvColumnException.class)
        );
    }

    @ParameterizedTest(name = "rejects {0}")
    @MethodSource("badHeaders")
    void rejectsAHeaderThatDoesNotFitTheTable(
        final String name,
        final String header,
        final Class<? extends Exception> expected
    )
        throws Exception
    {
        try (CsvReader csv = csvWithHeader(header)) {
            assertThrows(
                expected,
                () -> HeaderValidator.validate(TABLE, csv)
            );
        }
    }
}
