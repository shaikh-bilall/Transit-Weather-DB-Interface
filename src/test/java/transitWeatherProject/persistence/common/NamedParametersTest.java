package transitWeatherProject.persistence.common;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import transitWeatherProject.logic.domain.PreparedQuery;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NamedParametersTest {

    // ---------- named placeholders ----------

    @Test
    void replacesEachNameWithAPlaceholderInBindingOrder() {
        final NamedParameters.PositionalSql sql = NamedParameters.toPositional(
            "SELECT TOP (:RowLimit) * FROM T WHERE (:Route IS NULL OR R = :Route) AND D >= :Start",
            List.of("Start", "Route")
        );

        assertEquals("SELECT TOP (?) * FROM T WHERE (? IS NULL OR R = ?) AND D >= ?", sql.sql());
        assertEquals(List.of(PreparedQuery.ROW_LIMIT, 1, 1, 0), sql.bindingOrder());
    }

    @Test
    void leavesStringLiteralsAndCommentsAlone() {
        final NamedParameters.PositionalSql sql = NamedParameters.toPositional(
            "-- :Nothing here?\nSELECT 'it''s :Start' FROM T WHERE T = '08:00:00' AND D = :Start"
            + " LIMIT :RowLimit",
            List.of("Start")
        );

        assertEquals(
            "-- :Nothing here?\nSELECT 'it''s :Start' FROM T WHERE T = '08:00:00' AND D = ? LIMIT ?",
            sql.sql()
        );
        assertEquals(List.of(0, PreparedQuery.ROW_LIMIT), sql.bindingOrder());
    }

    @Test
    void sqlWithoutPlaceholdersIsUnchanged() {
        final NamedParameters.PositionalSql sql = NamedParameters.toPositional(
            "SELECT 1 FROM T",
            List.of()
        );

        assertEquals("SELECT 1 FROM T", sql.sql());
        assertEquals(List.of(), sql.bindingOrder());
    }

    @Test
    void positionalSqlKeepsItsOwnCopyOfTheBindingOrder() {
        final List<Integer> order = new ArrayList<>(List.of(0, PreparedQuery.ROW_LIMIT));

        final NamedParameters.PositionalSql sql = new NamedParameters.PositionalSql("SELECT ?, ?", order);
        order.add(1);

        assertEquals(List.of(0, PreparedQuery.ROW_LIMIT), sql.bindingOrder());
        assertThrows(
            UnsupportedOperationException.class,
            () -> sql.bindingOrder().add(1)
        );
    }

    // ---------- invalid SQL ----------

    // name, SQL, the query's parameters
    static Stream<Arguments> invalidSql() {
        return Stream.of(
            Arguments.of("an undeclared name",
                "SELECT :Missing LIMIT :RowLimit", List.of("Start")),
            Arguments.of("an unnamed placeholder",
                "SELECT ? LIMIT :RowLimit", List.of()),
            Arguments.of("an unterminated string literal",
                "SELECT 'open LIMIT :RowLimit", List.of()),
            Arguments.of("a parameter named like the row limit",
                "SELECT :RowLimit", List.of(NamedParameters.ROW_LIMIT))
        );
    }

    @ParameterizedTest(name = "rejects {0}")
    @MethodSource("invalidSql")
    void rejectsInvalidSql(
        final String name,
        final String sql,
        final List<String> parameterNames
    ) {
        assertThrows(
            IllegalArgumentException.class,
            () -> NamedParameters.toPositional(sql, parameterNames)
        );
    }
}
