package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

/**
 * A query as it appears in a menu.
 *
 * @param id    the query's identifier
 * @param title the query's name as shown in a menu
 */
public record QueryEntry(
    String id,
    String title
) {

    /**
     * Stores one menu entry.
     *
     * @param id    the query's identifier
     * @param title the query's name as shown in a menu
     */
    public QueryEntry {
        checkQueryEntry(id, title);
    }

    // Checks that the identifier and title are given.
    private static void checkQueryEntry(
        final String id,
        final String title
    ) {
        Preconditions.checkNotNull(
            id,
            "QueryEntry: id must not be null"
        );
        Preconditions.checkNotNull(
            title,
            "QueryEntry: title must not be null"
        );
    }
}
