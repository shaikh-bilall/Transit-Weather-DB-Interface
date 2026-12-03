package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

import java.util.List;

/**
 * A reference from some columns of one table to the rows of a parent table.
 *
 * @param parent        the name of the parent table
 * @param columns       the referencing columns
 * @param parentColumns the referenced columns of the parent table, if they were named
 */
public record ForeignKey(
    String parent,
    List<String> columns,
    List<String> parentColumns
) {

    /**
     * Stores one foreign key.
     *
     * @param parent        the name of the parent table
     * @param columns       the referencing columns
     * @param parentColumns the referenced columns of the parent table, if they were named
     */
    public ForeignKey {
        checkForeignKey(
            parent,
            columns,
            parentColumns
        );
    }

    /**
     * Finds the columns of the parent table that this foreign key references.
     *
     * @param parentTable the parent table
     * @return the referenced columns
     */
    public List<String> referencedColumns(
        final TableSchema parentTable
    ) {
        Preconditions.checkNotNull(
            parentTable,
            "ForeignKey.referencedColumns: parentTable must not be null"
        );

        return (parentColumns.isEmpty()) ? parentTable.primaryKey : parentColumns;
    }

    // Checks that the parent and both column lists are given.
    private static void checkForeignKey(
        final String parent,
        final List<String> columns,
        final List<String> parentColumns
    ) {
        Preconditions.checkNotNull(
            parent,
            "ForeignKey: parent must not be null"
        );
        Preconditions.checkNotNull(
            columns,
            "ForeignKey: columns must not be null"
        );
        Preconditions.checkNotNull(
            parentColumns,
            "ForeignKey: parentColumns must not be null"
        );
    }
}
