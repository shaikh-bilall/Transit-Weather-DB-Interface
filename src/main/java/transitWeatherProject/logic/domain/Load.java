package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;
import java.util.List;

/**
 * A load in progress: the steps still to run and the report so far.
 */
public record Load(List<LoadStep> remaining, LoadReport report) {

    public Load {
        checkLoad(remaining, report);
        remaining = List.copyOf(remaining);
    }

    public boolean finished() {
        return remaining.isEmpty();
    }

    public LoadStep nextStep() {
        Preconditions.checkState(!finished(), "Load.nextStep: the load must not be finished");
        return remaining.getFirst();
    }

    private static void checkLoad(List<LoadStep> remaining, LoadReport report) {
        Preconditions.checkNotNull(remaining, "Load: remaining must not be null");
        Preconditions.checkNotNull(report, "Load: report must not be null");
    }
}
