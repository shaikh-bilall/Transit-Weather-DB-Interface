package transitWeatherProject.persistence.mssql;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks how a T-SQL script is split into batches, without a server.
 */
class TsqlScriptsTest {

    // name, script, expected batches without surrounding whitespace
    static Stream<Arguments> scripts() {
        return Stream.of(
            Arguments.of("one batch",
                "SELECT 1;",
                List.of("SELECT 1;")),
            Arguments.of("batches separated by GO lines",
                "SELECT 1;\nGO\nSELECT 2;\nGO\nSELECT 3;",
                List.of("SELECT 1;", "SELECT 2;", "SELECT 3;")),
            Arguments.of("GO in any letter case and with spaces around it",
                "SELECT 1;\n  go  \nSELECT 2;\nGo\nSELECT 3;",
                List.of("SELECT 1;", "SELECT 2;", "SELECT 3;")),
            Arguments.of("GO inside a line",
                "SELECT 'GO here';\nSELECT 'GO' AS Word;",
                List.of("SELECT 'GO here';\nSELECT 'GO' AS Word;")),
            Arguments.of("a batch of comments only",
                "SELECT 1;\nGO\n-- only a comment\n-- and another\nGO\nSELECT 2;",
                List.of("SELECT 1;", "SELECT 2;")),
            Arguments.of("empty batches",
                "GO\n\nGO\nSELECT 1;\nGO\n",
                List.of("SELECT 1;")),
            Arguments.of("an empty script",
                "",
                List.of())
        );
    }

    @ParameterizedTest(name = "splits {0}")
    @MethodSource("scripts")
    void splitsAScriptIntoTheBatchesThatHoldSql(
        final String name,
        final String script,
        final List<String> expected
    ) {
        assertEquals(
            expected,
            TsqlScripts.batches(script).stream().map(String::strip).toList()
        );
    }
}
