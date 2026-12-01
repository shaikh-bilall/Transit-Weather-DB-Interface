package transitWeatherProject.schema;

import com.google.common.base.Preconditions;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * One table's shape as the database reports it, so that code follows
 * {@code schema.sql} without repeating it.
 */
public final class TableSchema {

    public final String name;
    public final List<String> columns;
    public final Set<String> required;
    public final List<String> primaryKey;
    public final List<String> nullableKey;
    public final Set<String> references;
    public final List<ForeignKey> foreignKeys;

    TableSchema(String name, TableColumns columns, List<ForeignKey> foreignKeys) {
        checkTableSchema(name, columns, foreignKeys);
        this.name = name;
        this.columns = Collections.unmodifiableList(columns.names());
        this.required = Collections.unmodifiableSet(columns.required());
        this.primaryKey = Collections.unmodifiableList(columns.primaryKey());
        this.nullableKey = Collections.unmodifiableList(columns.nullableKey());
        this.foreignKeys = Collections.unmodifiableList(foreignKeys);
        this.references = Collections.unmodifiableSet(parentTables(foreignKeys));
    }

    private static void checkTableSchema(String name, TableColumns columns, List<ForeignKey> foreignKeys) {
        Preconditions.checkNotNull(name, "TableSchema: name must not be null");
        Preconditions.checkNotNull(columns, "TableSchema: columns must not be null");
        Preconditions.checkNotNull(foreignKeys, "TableSchema: foreignKeys must not be null");
    }

    private static Set<String> parentTables(List<ForeignKey> foreignKeys) {
        Set<String> parents = new LinkedHashSet<>();
        for (ForeignKey fk : foreignKeys) {
            parents.add(fk.parent());
        }
        return parents;
    }
}
