package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

/**
 * A row the database refused, with where it came from ({@code file:line}).
 */
public record RejectedRow(String reason, String origin) {

    public RejectedRow {
        checkRejectedRow(reason, origin);
    }

    private static void checkRejectedRow(String reason, String origin) {
        Preconditions.checkNotNull(reason, "RejectedRow: reason must not be null");
        Preconditions.checkNotNull(origin, "RejectedRow: origin must not be null");
    }
}
