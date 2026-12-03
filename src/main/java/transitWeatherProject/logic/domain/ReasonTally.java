package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Row counts grouped by reason, with a few sample locations for each reason.
 */
public final class ReasonTally {

    /**
     * The most samples kept for one reason.
     */
    public static final int SAMPLES_PER_REASON = RemovedRows.SAMPLE_KEYS;

    private final Map<String, Long> counts = new LinkedHashMap<>();
    private final Map<String, List<String>> samples = new LinkedHashMap<>();

    /**
     * Counts one row for a reason.
     *
     * @param reason the reason
     * @param sample where the row is
     */
    public void add(
        final String reason,
        final String sample
    ) {
        add(reason, 1, List.of(sample));
    }

    /**
     * Counts several rows for a reason.
     *
     * @param reason     the reason
     * @param count      the number of rows
     * @param newSamples where some of the rows are
     */
    public void add(
        final String reason,
        final long count,
        final List<String> newSamples
    ) {
        Preconditions.checkNotNull(
            reason,
            "ReasonTally.add: reason must not be null"
        );
        Preconditions.checkNotNull(
            newSamples,
            "ReasonTally.add: newSamples must not be null"
        );

        counts.merge(reason, count, Long::sum);

        final List<String> kept = samples.computeIfAbsent(reason, k -> new ArrayList<>());
        for (String sample : newSamples) {
            if (kept.size() < SAMPLES_PER_REASON) {
                kept.add(sample);
            }
        }
    }

    /**
     * @return the number of rows over every reason
     */
    public long total() {
        return counts.values().stream().mapToLong(Long::longValue).sum();
    }

    /**
     * @return the number of rows for each reason
     */
    public Map<String, Long> byReason() {
        return Collections.unmodifiableMap(counts);
    }

    /**
     * Returns the sample locations kept for a reason.
     *
     * @param reason the reason
     * @return the samples, or none if the reason wasn't counted
     */
    public List<String> samples(
        final String reason
    ) {
        return samples.getOrDefault(reason, List.of());
    }
}
