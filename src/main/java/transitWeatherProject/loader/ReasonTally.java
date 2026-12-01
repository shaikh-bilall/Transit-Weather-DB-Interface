package transitWeatherProject.loader;

import com.google.common.base.Preconditions;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import transitWeatherProject.logic.domain.RemovedRows;

/**
 * Row counts grouped by reason, with a few sample locations for each reason.
 */
public final class ReasonTally {

    public static final int SAMPLES_PER_REASON = RemovedRows.SAMPLE_KEYS;

    private final Map<String, Long> counts = new LinkedHashMap<>();
    private final Map<String, List<String>> samples = new LinkedHashMap<>();

    void add(String reason, String sample) {
        add(reason, 1, List.of(sample));
    }

    void add(String reason, long count, List<String> newSamples) {
        Preconditions.checkNotNull(reason, "ReasonTally.add: reason must not be null");
        Preconditions.checkNotNull(newSamples, "ReasonTally.add: newSamples must not be null");
        counts.merge(reason, count, Long::sum);
        List<String> kept = samples.computeIfAbsent(reason, k -> new ArrayList<>());
        for (String sample : newSamples) {
            if (kept.size() < SAMPLES_PER_REASON) {
                kept.add(sample);
            }
        }
    }

    public long total() {
        return counts.values().stream().mapToLong(Long::longValue).sum();
    }

    public Map<String, Long> byReason() {
        return Collections.unmodifiableMap(counts);
    }

    public List<String> samples(String reason) {
        return samples.getOrDefault(reason, List.of());
    }
}
