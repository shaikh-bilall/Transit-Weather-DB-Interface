package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

import java.time.LocalDate;

/**
 * The first and last date the database has data for.
 *
 * @param first the first date
 * @param last  the last date
 */
public record DataPeriod(
    LocalDate first,
    LocalDate last
) {

    /**
     * Stores the period's dates.
     *
     * @param first the first date
     * @param last  the last date
     */
    public DataPeriod {
        checkDataPeriod(first, last);
    }

    // Checks that both dates are given and in order.
    private static void checkDataPeriod(
        final LocalDate first,
        final LocalDate last
    ) {
        Preconditions.checkNotNull(
            first,
            "DataPeriod: first must not be null"
        );
        Preconditions.checkNotNull(
            last,
            "DataPeriod: last must not be null"
        );
        Preconditions.checkArgument(
            !last.isBefore(first),
            "DataPeriod: last must not be before first"
        );
    }
}
