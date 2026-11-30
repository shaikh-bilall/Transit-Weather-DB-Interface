package transitWeatherProject.loader;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Counts for one table during a load: rows read, inserted, skipped and rejected,
 * plus rows the post-load integrity check removed.
 */
public final class TableStats {

    private static final int SAMPLES_PER_REASON = 3;

    public final String table;
    public long filesRead;
    public long rowsRead;
    public long inserted;
    /** Rows whose primary key was already in the database (or earlier in the files); not written. */
    public long skippedExisting;
    private final Map<String, Long> rejected = new LinkedHashMap<>();
    private final Map<String, List<String>> samples = new LinkedHashMap<>();
    private final Map<String, Long> removed = new LinkedHashMap<>();
    private final Map<String, List<String>> removedSamples = new LinkedHashMap<>();

    public TableStats(String table) {
        this.table = table;
    }

    /** Records rows the post-load integrity check deleted, with sample primary keys. */
    public void remove(String reason, long count, List<String> sampleKeys) {
        removed.merge(reason, count, Long::sum);
        List<String> list = removedSamples.computeIfAbsent(reason, k -> new ArrayList<>());
        for (String key : sampleKeys) {
            if (list.size() < SAMPLES_PER_REASON) {
                list.add(key);
            }
        }
    }

    public long removedTotal() {
        long total = 0;
        for (long count : removed.values()) {
            total += count;
        }
        return total;
    }

    public Map<String, Long> removedByReason() {
        return removed;
    }

    public List<String> removedSamples(String reason) {
        return removedSamples.getOrDefault(reason, List.of());
    }

    public void reject(String reason, String origin) {
        rejected.merge(reason, 1L, Long::sum);
        List<String> list = samples.computeIfAbsent(reason, k -> new ArrayList<>());
        if (list.size() < SAMPLES_PER_REASON) {
            list.add(origin);
        }
    }

    public long rejectedTotal() {
        long total = 0;
        for (long count : rejected.values()) {
            total += count;
        }
        return total;
    }

    public Map<String, Long> rejectedByReason() {
        return rejected;
    }

    public List<String> samples(String reason) {
        return samples.getOrDefault(reason, List.of());
    }
}
