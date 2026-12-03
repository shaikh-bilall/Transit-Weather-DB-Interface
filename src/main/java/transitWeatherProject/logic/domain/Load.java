package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

import java.util.List;

/**
 * A load in progress: the steps still to run and the report so far.
 * This class stores an immutable copy of the data and does not allow any modifications.
 *
 * @param remaining the steps still to run, in order
 * @param report    the report so far
 */
public record Load(
    List<LoadStep> remaining,
    LoadReport report
) {

    /**
     * Stores a load in progress.
     *
     * @param remaining the steps still to run, in order
     * @param report    the report so far
     */
    public Load {
        checkLoad(remaining, report);

        remaining = List.copyOf(remaining);
    }

    /**
     * @return {@code true} if no steps remain
     */
    public boolean finished() {
        return remaining.isEmpty();
    }

    /**
     * Returns the step to run next.
     *
     * @return the next step
     */
    public LoadStep nextStep() {
        Preconditions.checkState(
            !finished(),
            "Load.nextStep: the load must not be finished"
        );

        return remaining.getFirst();
    }

    // Checks that the remaining steps and the report are given.
    private static void checkLoad(
        final List<LoadStep> remaining,
        final LoadReport report
    ) {
        Preconditions.checkNotNull(
            remaining,
            "Load: remaining must not be null"
        );
        Preconditions.checkNotNull(
            report,
            "Load: report must not be null"
        );
    }
}
