package transitWeatherProject.persistence.common;

import com.google.common.base.Preconditions;

/**
 * Where a parameter's default comes from. A range parameter defaults to the smallest
 * or largest value of one column, looked up each time the query is prepared so it
 * follows the data. A setting such as a cutoff defaults to a fixed value.
 */
public sealed interface DefaultSource permits DefaultSource.ColumnEnd, DefaultSource.Fixed {

    record ColumnEnd(boolean maximum, String table, String column) implements DefaultSource {

        public ColumnEnd {
            checkColumnEnd(table, column);
        }

        private static void checkColumnEnd(String table, String column) {
            Preconditions.checkNotNull(table, "DefaultSource.ColumnEnd: table must not be null");
            Preconditions.checkNotNull(column, "DefaultSource.ColumnEnd: column must not be null");
        }
    }

    /**
     * The value is written as a person would enter it.
     */
    record Fixed(String text) implements DefaultSource {

        public Fixed {
            Preconditions.checkNotNull(text, "DefaultSource.Fixed: text must not be null");
        }
    }
}
