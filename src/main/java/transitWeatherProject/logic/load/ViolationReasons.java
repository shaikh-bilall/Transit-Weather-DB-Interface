package transitWeatherProject.logic.load;

import transitWeatherProject.logic.domain.ForeignKey;
import transitWeatherProject.logic.domain.TableSchema;

final class ViolationReasons {

    private ViolationReasons() {
    }

    static String nullPrimaryKey(TableSchema table, String column) {
        return "NULL primary key: " + table.name + "." + column;
    }

    static String foreignKey(TableSchema table, ForeignKey fk) {
        return "FOREIGN KEY " + table.name + fk.columns() + " -> " + fk.parent();
    }
}
