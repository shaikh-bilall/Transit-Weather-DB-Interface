package transitWeatherProject.logic.load;

import transitWeatherProject.logic.domain.ForeignKey;
import transitWeatherProject.logic.domain.TableSchema;

/**
 * The reasons a row is rejected or removed, as shown in a load's summary.
 */
final class ViolationReasons {

    // Prevents instantiation.
    private ViolationReasons() {
    }

    /**
     * Names a missing primary-key value.
     *
     * @param table  the row's table
     * @param column the primary-key column without a value
     * @return the reason
     */
    static String nullPrimaryKey(
        final TableSchema table,
        final String column
    ) {
        return "NULL primary key: " + table.name + "." + column;
    }

    /**
     * Names a broken foreign key.
     *
     * @param table      the row's table
     * @param foreignKey the foreign key the row breaks
     * @return the reason
     */
    static String foreignKey(
        final TableSchema table,
        final ForeignKey foreignKey
    ) {
        return "FOREIGN KEY " + table.name + foreignKey.columns() + " -> " + foreignKey.parent();
    }
}
