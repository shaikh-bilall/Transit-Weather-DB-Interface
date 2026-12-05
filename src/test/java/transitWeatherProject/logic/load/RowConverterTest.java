package transitWeatherProject.logic.load;

import org.junit.jupiter.api.Test;

import transitWeatherProject.logic.domain.TableColumns;
import transitWeatherProject.logic.domain.TableSchema;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class RowConverterTest {

    // A table keyed on Route and Stop, in that order, with one other column.
    private static final TableSchema TABLE = new TableSchema(
        "T",
        new TableColumns(List.of("Route", "Stop", "Note"), Set.of("Route", "Stop"), List.of("Route", "Stop")),
        List.of()
    );
    // A file whose columns are in another order than the table's.
    private static final List<String> HEADER = List.of("Note", "Stop", "Route");

    // ---------- primary keys ----------

    @Test
    void aRowWithEveryKeyValueHasNoEmptyKeyColumn() {
        final RowConverter converter = new RowConverter(TABLE, HEADER);

        assertEquals(Optional.empty(), converter.firstEmptyKeyColumn(new String[]{"", "10001", "11"}));
    }

    @Test
    void findsTheKeyColumnARowHasNoValueFor() {
        final RowConverter converter = new RowConverter(TABLE, HEADER);

        assertEquals(Optional.of("Stop"), converter.firstEmptyKeyColumn(new String[]{"x", "", "11"}));
    }

    @Test
    void findsTheFirstKeyColumnWhenSeveralHaveNoValue() {
        final RowConverter converter = new RowConverter(TABLE, HEADER);

        assertEquals(Optional.of("Route"), converter.firstEmptyKeyColumn(new String[]{"x", "", ""}));
    }

    // ---------- values ----------

    @Test
    void givesOneValuePerFieldWithNoValueForAnEmptyField() {
        final RowConverter converter = new RowConverter(TABLE, HEADER);

        assertArrayEquals(
            new Object[]{null, "10001", "11"},
            converter.toParameters(new String[]{"", "10001", "11"})
        );
    }
}
