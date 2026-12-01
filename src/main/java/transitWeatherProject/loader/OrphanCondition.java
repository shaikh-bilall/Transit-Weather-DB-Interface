package transitWeatherProject.loader;

import static transitWeatherProject.utils.SqlIdentifiers.quote;

import java.util.ArrayList;
import java.util.List;
import transitWeatherProject.exceptions.SchemaException;
import transitWeatherProject.schema.ForeignKey;
import transitWeatherProject.schema.TableSchema;

/**
 * A SQL condition on a child table's rows whose foreign key has every column set but
 * no matching parent row. A foreign key with a NULL column isn't checked, as in SQLite.
 */
final class OrphanCondition {

    private OrphanCondition() {
    }

    static String of(TableSchema child, ForeignKey fk, TableSchema parent) {
        requireParent(child, fk, parent);
        List<String> parentColumns = fk.referencedColumns(parent);
        String childTable = quote(child.name);
        String parentTable = quote(parent.name);
        List<String> notNull = new ArrayList<>();
        List<String> matches = new ArrayList<>();
        for (int i = 0; i < fk.columns().size(); i++) {
            String childColumn = childTable + "." + quote(fk.columns().get(i));
            notNull.add(childColumn + " IS NOT NULL");
            matches.add(parentTable + "." + quote(parentColumns.get(i)) + " = " + childColumn);
        }
        return String.join(" AND ", notNull) + " AND NOT EXISTS (SELECT 1 FROM " + parentTable + " WHERE "
                + String.join(" AND ", matches) + ")";
    }

    private static void requireParent(TableSchema child, ForeignKey fk, TableSchema parent) {
        if (parent == null) {
            throw new SchemaException("Table " + child.name + " references missing table " + fk.parent());
        }
    }
}
