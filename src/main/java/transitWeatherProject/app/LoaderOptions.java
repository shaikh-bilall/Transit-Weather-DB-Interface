package transitWeatherProject.app;

import java.nio.file.Path;

record LoaderOptions(Path dataDir, Path database, boolean reset, int batchSize, boolean helpRequested) {

    static final Path DEFAULT_DATA_DIR = Path.of("data");
    static final Path DEFAULT_DATABASE = Path.of("TransitWeather.db");
    static final int DEFAULT_BATCH_SIZE = 50_000;
}
