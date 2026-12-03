package transitWeatherProject.logic;

import com.google.common.base.Preconditions;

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

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The {@link LoadLogic} of the transit and weather database.
 */
public final class TransitWeatherLoadLogic implements LoadLogic {

    private final Path dataDir;
    private final int batchSize;

    /**
     * Starts the load logic for one data folder.
     *
     * @param dataDir   the folder that holds the pipeline's files
     * @param batchSize the number of rows saved together
     */
    public TransitWeatherLoadLogic(
        final Path dataDir,
        final int batchSize
    ) {
        checkTransitWeatherLoadLogic(dataDir, batchSize);

        this.dataDir = dataDir;
        this.batchSize = batchSize;
    }

    /**
     * Checks that the data folder holds the tables' files.
     *
     * @throws MissingDbDirectoryException if the data folder has no db folder
     */
    @Override
    public void checkDataFolder()
        throws MissingDbDirectoryException
    {
        new TableFiles(dataDir);
    }

    /**
     * @return {@code true} if the database has any tables
     */
    @Override
    public boolean hasTables()
        throws SQLException
    {
        return !Persistence.get().catalogue().tables().isEmpty();
    }

    /**
     * Drops every table and creates them again, empty.
     */
    @Override
    public void recreateTables()
        throws SQLException,
        IOException
    {
        Persistence.get().schema().recreateTables();
    }

    /**
     * Plans a load of every table from the data folder.
     *
     * @return the load, with no steps run yet
     * @throws ForeignKeyToMissingTableException if a foreign key references a table the database doesn't have
     * @throws ForeignKeyCycleException if the foreign keys form a cycle
     * @throws MissingDbDirectoryException if the data folder has no db folder
     * @throws SingleFileAndMonthlyShardsException if a table has both a single file and monthly files
     * @throws TableWithoutPrimaryKeyException if a table with files has no primary key
     */
    @Override
    public Load planLoad()
        throws SQLException,
        IOException,
        ForeignKeyToMissingTableException,
        ForeignKeyCycleException,
        MissingDbDirectoryException,
        SingleFileAndMonthlyShardsException,
        TableWithoutPrimaryKeyException
    {
        final List<TableSchema> tables = DependencyOrder.parentsFirst(Persistence.get().catalogue().tables());
        Preconditions.checkState(
            !tables.isEmpty(),
            "TransitWeatherLoadLogic.planLoad: the schema must exist"
        );

        final TableFiles files = new TableFiles(dataDir);
        final List<LoadStep> steps = new ArrayList<>();
        for (TableSchema table : tables) {
            steps.add(tableStep(table, files.forTable(table.name)));
        }
        steps.add(new ForeignKeyCleanupStep(tables));
        steps.add(new IndexStep());

        return new Load(steps, new LoadReport(List.of()));
    }

    /**
     * Runs the next step of a load.
     *
     * @param load the load in progress
     * @return the load with that step done
     * @throws MissingCsvHeaderException if a file has no header row
     * @throws DuplicateCsvColumnException if a file's header names a column twice
     * @throws UnterminatedQuotedFieldException if a file ends inside a quoted field
     * @throws RowWiderThanHeaderException if a row has more fields than its header
     * @throws RowNarrowerThanHeaderException if a row has fewer fields than its header
     * @throws UnknownCsvColumnException if a file has a column its table doesn't have
     * @throws MissingRequiredCsvColumnException if a file lacks a column its table requires
     */
    @Override
    public Load runNextStep(
        final Load load
    )
        throws SQLException,
        IOException,
        MissingCsvHeaderException,
        DuplicateCsvColumnException,
        UnterminatedQuotedFieldException,
        RowWiderThanHeaderException,
        RowNarrowerThanHeaderException,
        UnknownCsvColumnException,
        MissingRequiredCsvColumnException
    {
        Preconditions.checkNotNull(
            load,
            "TransitWeatherLoadLogic.runNextStep: load must not be null"
        );
        Preconditions.checkArgument(
            !load.finished(),
            "TransitWeatherLoadLogic.runNextStep: load must not be finished"
        );

        final Database database = Persistence.get();
        final List<TableStats> report = new ArrayList<>(load.report().tables());
        database.rows().startBulkLoad();
        try {
            switch (load.nextStep()) {
                case LoadTableStep step -> report.add(
                    new TableLoader(batchSize).load(step.table(), step.files())
                );
                case ForeignKeyCleanupStep step -> removeForeignKeyViolations(
                    database,
                    step.tables(),
                    report
                );
                case IndexStep _ -> buildIndexes(database);
            }
        } finally {
            database.rows().finishBulkLoad();
        }

        return new Load(
            load.remaining().subList(1, load.remaining().size()),
            new LoadReport(report)
        );
    }

    // Checks that the data folder is given and the batch size is positive.
    private static void checkTransitWeatherLoadLogic(
        final Path dataDir,
        final int batchSize
    ) {
        Preconditions.checkNotNull(
            dataDir,
            "TransitWeatherLoadLogic: dataDir must not be null"
        );
        Preconditions.checkArgument(
            batchSize > 0,
            "TransitWeatherLoadLogic: batchSize must be positive"
        );
    }

    // Plans the step that loads one table, which needs a primary key if it has files.
    private static LoadTableStep tableStep(
        final TableSchema table,
        final List<Path> files
    )
        throws TableWithoutPrimaryKeyException
    {
        if (
            !files.isEmpty() &&
            table.primaryKey.isEmpty()
        ) {
            throw new TableWithoutPrimaryKeyException();
        }

        return new LoadTableStep(table, files);
    }

    // Removes the rows whose references don't hold and adds them to the report.
    private static void removeForeignKeyViolations(
        final Database database,
        final List<TableSchema> tables,
        final List<TableStats> report
    )
        throws SQLException
    {
        final Map<String, TableStats> byTable = new LinkedHashMap<>();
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

    // Builds the indexes and the statistics.
    private static void buildIndexes(
        final Database database
    )
        throws SQLException,
        IOException
    {
        database.schema().createIndexes();
        database.schema().updateStatistics();
    }
}
