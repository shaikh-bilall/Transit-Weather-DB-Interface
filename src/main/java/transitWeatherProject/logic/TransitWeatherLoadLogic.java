package transitWeatherProject.logic;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import transitWeatherProject.logic.domain.ForeignKeyCleanupStep;
import transitWeatherProject.logic.domain.IndexStep;
import transitWeatherProject.logic.domain.Load;
import transitWeatherProject.logic.domain.LoadReport;
import transitWeatherProject.logic.domain.LoadStep;
import transitWeatherProject.logic.domain.LoadTableStep;
import transitWeatherProject.logic.domain.TableSchema;
import transitWeatherProject.logic.domain.TableStats;
import transitWeatherProject.logic.exceptions.ForeignKeyCycleException;
import transitWeatherProject.logic.exceptions.ForeignKeyToMissingTableException;
import transitWeatherProject.logic.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.logic.exceptions.TableWithoutPrimaryKeyException;
import transitWeatherProject.logic.exceptions.UnknownCsvColumnException;
import transitWeatherProject.logic.load.DependencyOrder;
import transitWeatherProject.logic.load.IntegrityChecker;
import transitWeatherProject.logic.load.TableLoader;
import transitWeatherProject.logic.load.csv.exceptions.DuplicateCsvColumnException;
import transitWeatherProject.logic.load.csv.exceptions.MissingCsvHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowNarrowerThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowWiderThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.UnterminatedQuotedFieldException;
import transitWeatherProject.logic.load.datafiles.TableFiles;
import transitWeatherProject.logic.load.datafiles.exceptions.MissingDbDirectoryException;
import transitWeatherProject.logic.load.datafiles.exceptions.SingleFileAndMonthlyShardsException;
import transitWeatherProject.persistence.Database;
import transitWeatherProject.persistence.Persistence;

/**
 * Nothing here is specific to a table: the tables, their columns and their foreign
 * keys come from the database's catalogue. The pipeline's validators are responsible
 * for the data matching the schema. The database's own constraints are the safety
 * net, and any row they reject is reported, not loaded.
 */
public final class TransitWeatherLoadLogic implements LoadLogic {

    private final Path dataDir;
    private final int batchSize;

    public TransitWeatherLoadLogic(Path dataDir, int batchSize) {
        checkTransitWeatherLoadLogic(dataDir, batchSize);
        this.dataDir = dataDir;
        this.batchSize = batchSize;
    }

    /**
     * @throws MissingDbDirectoryException if the data directory has no db folder
     */
    @Override
    public void checkDataFolder() throws MissingDbDirectoryException {
        new TableFiles(dataDir);
    }

    @Override
    public boolean hasTables() throws SQLException {
        return !Persistence.get().catalogue().tables().isEmpty();
    }

    @Override
    public void recreateTables() throws SQLException, IOException {
        Persistence.get().schema().recreateTables();
    }

    /**
     * @throws ForeignKeyToMissingTableException if a foreign key references a table the database doesn't have
     * @throws ForeignKeyCycleException if the foreign keys form a cycle
     * @throws MissingDbDirectoryException if the data directory has no db folder
     * @throws SingleFileAndMonthlyShardsException if a table has both a single file and monthly shards
     * @throws TableWithoutPrimaryKeyException if a table with files has no primary key
     */
    @Override
    public Load planLoad()
            throws SQLException, IOException, ForeignKeyToMissingTableException, ForeignKeyCycleException,
            MissingDbDirectoryException, SingleFileAndMonthlyShardsException, TableWithoutPrimaryKeyException {
        List<TableSchema> tables = DependencyOrder.parentsFirst(Persistence.get().catalogue().tables());
        Preconditions.checkState(!tables.isEmpty(), "TransitWeatherLoadLogic.planLoad: the schema must exist");
        TableFiles files = new TableFiles(dataDir);
        List<LoadStep> steps = new ArrayList<>();
        for (TableSchema table : tables) {
            steps.add(tableStep(table, files.forTable(table.name)));
        }
        steps.add(new ForeignKeyCleanupStep(tables));
        steps.add(new IndexStep());
        return new Load(steps, new LoadReport(List.of()));
    }

    /**
     * @throws MissingCsvHeaderException if a file has no header row
     * @throws DuplicateCsvColumnException if a file's header names a column twice
     * @throws UnterminatedQuotedFieldException if a file ends inside a quoted field
     * @throws RowWiderThanHeaderException if a row has more fields than its header
     * @throws RowNarrowerThanHeaderException if a row has fewer fields than its header
     * @throws UnknownCsvColumnException if a file has a column its table doesn't have
     * @throws MissingRequiredCsvColumnException if a file lacks a column its table requires
     */
    @Override
    public Load runNextStep(Load load)
            throws SQLException, IOException, MissingCsvHeaderException, DuplicateCsvColumnException,
            UnterminatedQuotedFieldException, RowWiderThanHeaderException, RowNarrowerThanHeaderException,
            UnknownCsvColumnException, MissingRequiredCsvColumnException {
        Preconditions.checkNotNull(load, "TransitWeatherLoadLogic.runNextStep: load must not be null");
        Preconditions.checkArgument(!load.finished(), "TransitWeatherLoadLogic.runNextStep: load must not be finished");
        Database database = Persistence.get();
        List<TableStats> report = new ArrayList<>(load.report().tables());
        database.rows().startBulkLoad();
        try {
            switch (load.nextStep()) {
                case LoadTableStep step -> report.add(new TableLoader(batchSize).load(step.table(), step.files()));
                case ForeignKeyCleanupStep step -> removeForeignKeyViolations(database, step.tables(), report);
                case IndexStep _ -> buildIndexes(database);
            }
        } finally {
            database.rows().finishBulkLoad();
        }
        return new Load(load.remaining().subList(1, load.remaining().size()), new LoadReport(report));
    }

    private static void checkTransitWeatherLoadLogic(Path dataDir, int batchSize) {
        Preconditions.checkNotNull(dataDir, "TransitWeatherLoadLogic: dataDir must not be null");
        Preconditions.checkArgument(batchSize > 0, "TransitWeatherLoadLogic: batchSize must be positive");
    }

    private static LoadTableStep tableStep(TableSchema table, List<Path> files) throws TableWithoutPrimaryKeyException {
        if (!files.isEmpty() && table.primaryKey.isEmpty()) {
            throw new TableWithoutPrimaryKeyException();
        }
        return new LoadTableStep(table, files);
    }

    private static void removeForeignKeyViolations(Database database, List<TableSchema> tables,
                                                   List<TableStats> report) throws SQLException {
        Map<String, TableStats> byTable = new LinkedHashMap<>();
        for (TableStats stats : report) {
            byTable.put(stats.table, stats);
        }
        new IntegrityChecker(database.rows()).removeViolations(tables, byTable);
        for (TableStats stats : byTable.values()) {
            if (!report.contains(stats)) {
                report.add(stats);
            }
        }
    }

    private static void buildIndexes(Database database) throws SQLException, IOException {
        database.schema().createIndexes();
        database.schema().updateStatistics();
    }
}
