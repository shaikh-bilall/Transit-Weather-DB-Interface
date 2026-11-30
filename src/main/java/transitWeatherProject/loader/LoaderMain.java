package transitWeatherProject.loader;

import java.nio.file.Path;
import java.sql.Connection;
import java.util.Map;

/**
 * Command-line entry point for populating the database from the pipeline's
 * {@code data/db/} files.
 *
 * <pre>
 * java transitWeatherProject.loader.LoaderMain [--data-dir data] [--db TransitWeather.db]
 *                                              [--reset] [--batch-size 50000]
 * </pre>
 *
 * <ul>
 *   <li>{@code --data-dir}: the directory containing the pipeline's {@code db/} folder
 *       (default {@code data}, in the directory the loader is run from).</li>
 *   <li>{@code --db}: SQLite database file to create or update (default {@code TransitWeather.db}).</li>
 *   <li>{@code --reset}: drop and re-create all tables before loading, which deletes all data.
 *       The schema is always created when the file has no tables.</li>
 *   <li>{@code --batch-size}: rows per batch and transaction (default 50,000).</li>
 * </ul>
 *
 * Without {@code --reset}, rows already in the database are kept and only rows with
 * a new primary key are added, so new months or academic years can be loaded into an
 * existing database.
 */
public final class LoaderMain {

    private LoaderMain() {
    }

    public static void main(String[] args) {
        Path dataDir = Path.of("data");
        Path db = Path.of("TransitWeather.db");
        boolean reset = false;
        int batchSize = 50_000;
        try {
            for (int i = 0; i < args.length; i++) {
                switch (args[i]) {
                    case "--data-dir" -> dataDir = Path.of(value(args, ++i, "--data-dir"));
                    case "--db" -> db = Path.of(value(args, ++i, "--db"));
                    case "--reset" -> reset = true;
                    case "--batch-size" -> {
                        batchSize = Integer.parseInt(value(args, ++i, "--batch-size"));
                        if (batchSize < 1) {
                            throw new IllegalArgumentException("--batch-size must be positive.");
                        }
                    }
                    case "-h", "--help" -> {
                        usage();
                        return;
                    }
                    default -> throw new IllegalArgumentException("Unknown argument: " + args[i]);
                }
            }
        } catch (IllegalArgumentException e) {
            System.err.println("Error: " + e.getMessage());
            usage();
            System.exit(2);
            return;
        }

        long started = System.nanoTime();
        try {
            TableFiles files = new TableFiles(dataDir);
            try (Connection connection = DatabaseLoader.open(db)) {
                boolean empty = !DatabaseLoader.hasSchema(connection);
                if (reset || empty) {
                    System.out.println((empty ? "Creating schema in " : "Resetting ") + db.toAbsolutePath());
                    DatabaseLoader.resetSchema(connection);
                } else {
                    System.out.println("Adding to existing " + db.toAbsolutePath());
                }
                DatabaseLoader loader = new DatabaseLoader(connection, batchSize, System.out);
                loader.load(files);
                printSummary(loader.stats());
            }
        } catch (Exception e) {
            System.err.println("Load failed: " + e.getMessage());
            System.exit(1);
        }
        System.out.printf("Finished in %.1f s.%n", (System.nanoTime() - started) / 1e9);
    }

    private static void printSummary(Map<String, TableStats> stats) {
        System.out.println();
        System.out.printf("%-16s %14s %14s %16s %12s %12s%n", "Table", "Rows read", "Inserted",
                "Already present", "Rejected", "Removed");
        for (TableStats ts : stats.values()) {
            System.out.printf("%-16s %,14d %,14d %,16d %,12d %,12d%n", ts.table, ts.rowsRead,
                    ts.inserted, ts.skippedExisting, ts.rejectedTotal(), ts.removedTotal());
        }
        for (TableStats ts : stats.values()) {
            if (ts.rejectedByReason().isEmpty()) {
                continue;
            }
            System.out.println();
            System.out.println("Rejected " + ts.table + " rows:");
            for (Map.Entry<String, Long> e : ts.rejectedByReason().entrySet()) {
                System.out.printf("  %,12d  %s   e.g. %s%n", e.getValue(), e.getKey(),
                        String.join(", ", ts.samples(e.getKey())));
            }
        }
        for (TableStats ts : stats.values()) {
            if (ts.removedByReason().isEmpty()) {
                continue;
            }
            System.out.println();
            System.out.println("Removed " + ts.table + " rows (key check after loading):");
            for (Map.Entry<String, Long> e : ts.removedByReason().entrySet()) {
                System.out.printf("  %,12d  %s   e.g. %s%n", e.getValue(), e.getKey(),
                        String.join(", ", ts.removedSamples(e.getKey())));
            }
        }
        System.out.println();
    }

    private static String value(String[] args, int index, String flag) {
        if (index >= args.length) {
            throw new IllegalArgumentException(flag + " needs a value.");
        }
        return args[index];
    }

    private static void usage() {
        System.err.println("Usage: LoaderMain [--data-dir data] [--db TransitWeather.db]"
                + " [--reset] [--batch-size 50000]");
    }
}
