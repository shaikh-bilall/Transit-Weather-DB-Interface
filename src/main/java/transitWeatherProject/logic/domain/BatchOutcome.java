package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

import java.util.List;

/**
 * What happened to the rows of one saved {@link InsertBatch}.
 * This class stores an immutable copy of the data and does not allow any modifications.
 *
 * @param inserted       the number of rows written
 * @param alreadyPresent the number of rows that were already in the database
 * @param rejected       the rows the database refused
 */
public record BatchOutcome(
    long inserted,
    long alreadyPresent,
    List<RejectedRow> rejected
) {

    /**
     * Stores the outcome of one saved batch.
     *
     * @param inserted       the number of rows written
     * @param alreadyPresent the number of rows that were already in the database
     * @param rejected       the rows the database refused
     */
    public BatchOutcome {
        checkBatchOutcome(
            inserted,
            alreadyPresent,
            rejected
        );

        rejected = List.copyOf(rejected);
    }

    // Checks that the counts are not negative and the rejected rows are given.
    private static void checkBatchOutcome(
        final long inserted,
        final long alreadyPresent,
        final List<RejectedRow> rejected
    ) {
        Preconditions.checkArgument(
            inserted >= 0,
            "BatchOutcome: inserted must not be negative"
        );
        Preconditions.checkArgument(
            alreadyPresent >= 0,
            "BatchOutcome: alreadyPresent must not be negative"
        );
        Preconditions.checkNotNull(
            rejected,
            "BatchOutcome: rejected must not be null"
        );
    }
}
