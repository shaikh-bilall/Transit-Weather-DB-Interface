package transitWeatherProject.persistence.common;

import com.google.common.base.Preconditions;

/**
 * Where a parameter's default value comes from.
 */
public sealed interface DefaultSource permits DefaultSource.ColumnEnd, DefaultSource.Fixed {

    /**
     * A default that is the smallest or largest value of one column.
     *
     * @param maximum {@code true} for the largest value, {@code false} for the smallest
     * @param table   the column's table
     * @param column  the column
     */
    record ColumnEnd(
        boolean maximum,
        String table,
        String column
    ) implements DefaultSource {

        /**
         * Stores a default that comes from the data.
         *
         * @param maximum {@code true} for the largest value, {@code false} for the smallest
         * @param table   the column's table
         * @param column  the column
         */
        public ColumnEnd {
            checkColumnEnd(table, column);
        }

        // Checks that the table and column are given.
        private static void checkColumnEnd(
            final String table,
            final String column
        ) {
            Preconditions.checkNotNull(
                table,
                "DefaultSource.ColumnEnd: table must not be null"
            );
            Preconditions.checkNotNull(
                column,
                "DefaultSource.ColumnEnd: column must not be null"
            );
        }
    }

    /**
     * A default that is a fixed value.
     *
     * @param text the value, as the user would enter it
     */
    record Fixed(
        String text
    ) implements DefaultSource {

        /**
         * Stores a fixed default.
         *
         * @param text the value, as the user would enter it
         */
        public Fixed {
            checkFixed(text);
        }

        // Checks that the value is given.
        private static void checkFixed(
            final String text
        ) {
            Preconditions.checkNotNull(
                text,
                "DefaultSource.Fixed: text must not be null"
            );
        }
    }
}
