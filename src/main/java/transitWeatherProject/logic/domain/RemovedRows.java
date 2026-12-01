package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;
import java.util.List;

/**
 * How many rows were removed for one reason, with the primary keys of a few of them.
 */
public record RemovedRows(long count, List<String> sampleKeys) {

    public static final int SAMPLE_KEYS = 3;

    public RemovedRows {
        checkRemovedRows(count, sampleKeys);
        sampleKeys = List.copyOf(sampleKeys);
    }

    private static void checkRemovedRows(long count, List<String> sampleKeys) {
        Preconditions.checkArgument(count >= 0, "RemovedRows: count must not be negative");
        Preconditions.checkNotNull(sampleKeys, "RemovedRows: sampleKeys must not be null");
    }
}
