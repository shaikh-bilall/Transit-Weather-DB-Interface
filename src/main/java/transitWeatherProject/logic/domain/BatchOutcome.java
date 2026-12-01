package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;
import java.util.List;

public record BatchOutcome(long inserted, long alreadyPresent, List<RejectedRow> rejected) {

    public BatchOutcome {
        checkBatchOutcome(inserted, alreadyPresent, rejected);
        rejected = List.copyOf(rejected);
    }

    private static void checkBatchOutcome(long inserted, long alreadyPresent, List<RejectedRow> rejected) {
        Preconditions.checkArgument(inserted >= 0, "BatchOutcome: inserted must not be negative");
        Preconditions.checkArgument(alreadyPresent >= 0, "BatchOutcome: alreadyPresent must not be negative");
        Preconditions.checkNotNull(rejected, "BatchOutcome: rejected must not be null");
    }
}
