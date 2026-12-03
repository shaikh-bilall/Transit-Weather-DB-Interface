package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

import java.util.List;

/**
 * How many rows were removed for one reason, with the primary keys of a few of them.
 * This class stores an immutable copy of the data and does not allow any modifications.
 *
 * @param count      the number of rows removed
 * @param sampleKeys the primary keys of a few of them
 */
public record RemovedRows(
    long count,
    List<String> sampleKeys
) {

    /**
     * The most sample keys kept.
     */
    public static final int SAMPLE_KEYS = 3;

    /**
     * Stores the rows removed for one reason.
     *
     * @param count      the number of rows removed
     * @param sampleKeys the primary keys of a few of them
     */
    public RemovedRows {
        checkRemovedRows(count, sampleKeys);

        sampleKeys = List.copyOf(sampleKeys);
    }

    // Checks that the count is not negative and the sample keys are given.
    private static void checkRemovedRows(
        final long count,
        final List<String> sampleKeys
    ) {
        Preconditions.checkArgument(
            count >= 0,
            "RemovedRows: count must not be negative"
        );
        Preconditions.checkNotNull(
            sampleKeys,
            "RemovedRows: sampleKeys must not be null"
        );
    }
}
