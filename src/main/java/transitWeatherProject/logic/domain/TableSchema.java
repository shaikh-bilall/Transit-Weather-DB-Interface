package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * One table's shape: its columns, keys and the tables it references.
 */
public final class TableSchema {

    /**
     * The table's name.
     */
    public final String name;
    /**
     * The names of every column, in order.
     */
    public final List<String> columns;
    /**
     * The columns that must have a value.
     */
    public final Set<String> required;
    /**
     * The columns of the primary key, in order.
     */
    public final List<String> primaryKey;
    /**
     * The names of the tables this table references.
     */
    public final Set<String> references;
    /**
     * The table's foreign keys.
     */
    public final List<ForeignKey> foreignKeys;

    /**
     * Stores one table's shape.
     *
     * @param name        the table's name
     * @param columns     the table's columns
     * @param foreignKeys the table's foreign keys
     */
    public TableSchema(
        final String name,
        final TableColumns columns,
        final List<ForeignKey> foreignKeys
    ) {
        checkTableSchema(
            name,
            columns,
            foreignKeys
        );

        this.name = name;
        this.columns = Collections.unmodifiableList(columns.names());
        this.required = Collections.unmodifiableSet(columns.required());
        this.primaryKey = Collections.unmodifiableList(columns.primaryKey());
        this.foreignKeys = Collections.unmodifiableList(foreignKeys);
        this.references = Collections.unmodifiableSet(parentTables(foreignKeys));
    }

    // Checks that the name, columns and foreign keys are given.
    private static void checkTableSchema(
        final String name,
        final TableColumns columns,
        final List<ForeignKey> foreignKeys
    ) {
        Preconditions.checkNotNull(
            name,
            "TableSchema: name must not be null"
        );
        Preconditions.checkNotNull(
            columns,
            "TableSchema: columns must not be null"
        );
        Preconditions.checkNotNull(
            foreignKeys,
            "TableSchema: foreignKeys must not be null"
        );
    }

    // Returns the names of the tables the foreign keys reference.
    private static Set<String> parentTables(
        final List<ForeignKey> foreignKeys
    ) {
        final Set<String> parents = new LinkedHashSet<>();
        for (ForeignKey foreignKey : foreignKeys) {
            parents.add(foreignKey.parent());
        }
        return parents;
    }
}
