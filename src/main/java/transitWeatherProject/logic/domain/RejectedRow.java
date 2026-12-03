package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

/**
 * A row the database refused, with where it came from.
 *
 * @param reason why the row was refused
 * @param origin where the row came from
 */
public record RejectedRow(
    String reason,
    String origin
) {

    /**
     * Stores one refused row.
     *
     * @param reason why the row was refused
     * @param origin where the row came from
     */
    public RejectedRow {
        checkRejectedRow(reason, origin);
    }

    // Checks that the reason and origin are given.
    private static void checkRejectedRow(
        final String reason,
        final String origin
    ) {
        Preconditions.checkNotNull(
            reason,
            "RejectedRow: reason must not be null"
        );
        Preconditions.checkNotNull(
            origin,
            "RejectedRow: origin must not be null"
        );
    }
}
