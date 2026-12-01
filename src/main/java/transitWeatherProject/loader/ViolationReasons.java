package transitWeatherProject.loader;

import transitWeatherProject.schema.ForeignKey;
import transitWeatherProject.schema.TableSchema;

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
