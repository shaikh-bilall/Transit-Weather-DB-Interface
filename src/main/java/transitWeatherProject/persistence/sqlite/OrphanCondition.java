package transitWeatherProject.persistence.sqlite;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.ForeignKey;
import transitWeatherProject.logic.domain.TableSchema;

import java.util.ArrayList;
import java.util.List;

import static transitWeatherProject.persistence.sqlite.SqlIdentifiers.quote;

/**
 * The condition that matches a child table's rows with no parent row for a foreign key.
 */
final class OrphanCondition {

    // Prevents instantiation.
    private OrphanCondition() {
    }

    /**
     * Returns the condition that matches a child table's rows with no parent row for a foreign key.
     *
     * @param child      the child table
     * @param foreignKey the foreign key
     * @param parent     the table the foreign key references
     * @return the condition, as SQL
     */
    static String of(
        final TableSchema child,
        final ForeignKey foreignKey,
        final TableSchema parent
    ) {
        checkOrphanCondition(
            child,
            foreignKey,
            parent
        );

        final List<String> parentColumns = foreignKey.referencedColumns(parent);
        final String childTable = quote(child.name);
        final String parentTable = quote(parent.name);
        final List<String> notNull = new ArrayList<>();
        final List<String> matches = new ArrayList<>();
        for (int i = 0; i < foreignKey.columns().size(); i++) {
            final String childColumn = childTable + "." + quote(foreignKey.columns().get(i));
            notNull.add(childColumn + " IS NOT NULL");
            matches.add(parentTable + "." + quote(parentColumns.get(i)) + " = " + childColumn);
        }

        return String.join(" AND ", notNull) + " AND NOT EXISTS (SELECT 1 FROM " + parentTable + " WHERE "
            + String.join(" AND ", matches) + ")";
    }

    // Checks that both tables and the foreign key are given.
    private static void checkOrphanCondition(
        final TableSchema child,
        final ForeignKey foreignKey,
        final TableSchema parent
    ) {
        Preconditions.checkNotNull(
            child,
            "OrphanCondition.of: child must not be null"
        );
        Preconditions.checkNotNull(
            foreignKey,
            "OrphanCondition.of: foreignKey must not be null"
        );
        Preconditions.checkNotNull(
            parent,
            "OrphanCondition.of: parent must not be null"
        );
    }
}
