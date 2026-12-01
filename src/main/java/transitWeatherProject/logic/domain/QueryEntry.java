package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

/**
 * A query as it appears in a menu, before its defaults are looked up.
 */
public record QueryEntry(String id, String title) {

    public QueryEntry {
        checkQueryEntry(id, title);
    }

    private static void checkQueryEntry(String id, String title) {
        Preconditions.checkNotNull(id, "QueryEntry: id must not be null");
        Preconditions.checkNotNull(title, "QueryEntry: title must not be null");
    }
}
