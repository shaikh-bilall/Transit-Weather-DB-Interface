package transitWeatherProject.app;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import transitWeatherProject.logic.LoadLogic;
import transitWeatherProject.logic.QueryLogic;
import transitWeatherProject.logic.domain.Load;
import transitWeatherProject.logic.domain.ParameterSpec;
import transitWeatherProject.logic.domain.PreparedQuery;
import transitWeatherProject.logic.domain.QueryEntry;
import transitWeatherProject.logic.domain.QueryResult;
import transitWeatherProject.logic.exceptions.EndDateBeforeDataException;
import transitWeatherProject.logic.exceptions.EndDateBeforeStartDateException;
import transitWeatherProject.logic.exceptions.ForeignKeyCycleException;
import transitWeatherProject.logic.exceptions.ForeignKeyToMissingTableException;
import transitWeatherProject.logic.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.logic.exceptions.StartDateAfterDataException;
import transitWeatherProject.logic.exceptions.StartDateAfterEndDateException;
import transitWeatherProject.logic.exceptions.TableWithoutPrimaryKeyException;
import transitWeatherProject.logic.exceptions.UnknownCsvColumnException;
import transitWeatherProject.logic.exceptions.ValueAboveMaximumException;
import transitWeatherProject.logic.exceptions.ValueBelowMinimumException;
import transitWeatherProject.logic.exceptions.ValueNotADateException;
import transitWeatherProject.logic.exceptions.ValueNotADecimalNumberException;
import transitWeatherProject.logic.exceptions.ValueNotATimeException;
import transitWeatherProject.logic.exceptions.ValueNotAWholeNumberException;
import transitWeatherProject.logic.exceptions.ValueNotInDataException;
import transitWeatherProject.logic.load.csv.exceptions.DuplicateCsvColumnException;
import transitWeatherProject.logic.load.csv.exceptions.MissingCsvHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowNarrowerThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowWiderThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.UnterminatedQuotedFieldException;
import transitWeatherProject.logic.load.datafiles.exceptions.MissingDbDirectoryException;
import transitWeatherProject.logic.load.datafiles.exceptions.SingleFileAndMonthlyShardsException;

public final class TransitWeatherApplication implements Application {

    private final QueryLogic queries;
    private final LoadLogic loads;

    public TransitWeatherApplication(QueryLogic queries, LoadLogic loads) {
        checkTransitWeatherApplication(queries, loads);
        this.queries = queries;
        this.loads = loads;
    }

    @Override
    public List<QueryEntry> predefinedQueries() throws IOException {
        return queries.predefinedQueries();
    }

    @Override
    public List<QueryEntry> browseQueries() throws IOException {
        return queries.browseQueries();
    }

    @Override
    public PreparedQuery open(QueryEntry entry) throws SQLException, IOException {
        Preconditions.checkNotNull(entry, "TransitWeatherApplication.open: entry must not be null");
        return queries.prepare(entry.id());
    }

    /**
     * @throws ValueNotADateException if the parameter is a date and the input isn't one
     * @throws ValueNotATimeException if the parameter is a time and the input isn't one
     * @throws ValueNotAWholeNumberException if the parameter is an integer and the input isn't one
     * @throws ValueNotADecimalNumberException if the parameter is a decimal and the input isn't a number
     * @throws ValueBelowMinimumException if the number is below the parameter's minimum
     * @throws ValueAboveMaximumException if the number is above the parameter's maximum
     * @throws StartDateAfterEndDateException if the first date is after the query's last date
     * @throws EndDateBeforeStartDateException if the last date is before the query's first date
     * @throws ValueNotInDataException if the text isn't one of the values in the data
     * @throws StartDateAfterDataException if the first date is after the last date in the data
     * @throws EndDateBeforeDataException if the last date is before the first date in the data
     */
    @Override
    public PreparedQuery enter(PreparedQuery query, int parameter, String input)
            throws SQLException, ValueNotADateException, ValueNotATimeException, ValueNotAWholeNumberException,
            ValueNotADecimalNumberException, ValueBelowMinimumException, ValueAboveMaximumException,
            StartDateAfterEndDateException, EndDateBeforeStartDateException, ValueNotInDataException,
            StartDateAfterDataException, EndDateBeforeDataException {
        Preconditions.checkNotNull(query, "TransitWeatherApplication.enter: query must not be null");
        Preconditions.checkElementIndex(parameter, query.parameters().size(),
                "TransitWeatherApplication.enter: parameter");
        Preconditions.checkNotNull(input, "TransitWeatherApplication.enter: input must not be null");
        return queries.withInput(query, parameter, input);
    }

    @Override
    public List<String> knownValues(ParameterSpec parameter, int limit) throws SQLException {
        Preconditions.checkNotNull(parameter, "TransitWeatherApplication.knownValues: parameter must not be null");
        return queries.knownValues(parameter, limit);
    }

    @Override
    public Object dataEnd(ParameterSpec parameter, boolean last) throws SQLException {
        Preconditions.checkNotNull(parameter, "TransitWeatherApplication.dataEnd: parameter must not be null");
        return queries.dataEnd(parameter, last);
    }

    @Override
    public QueryResult run(PreparedQuery query) throws SQLException {
        Preconditions.checkNotNull(query, "TransitWeatherApplication.run: query must not be null");
        return queries.run(query);
    }

    @Override
    public void createTablesIfMissing() throws SQLException, IOException {
        if (!loads.hasTables()) {
            loads.recreateTables();
        }
    }

    @Override
    public void deleteAllData() throws SQLException, IOException {
        loads.recreateTables();
    }

    /**
     * @throws ForeignKeyToMissingTableException if a foreign key references a table the database doesn't have
     * @throws ForeignKeyCycleException if the foreign keys form a cycle
     * @throws MissingDbDirectoryException if the data directory has no db folder
     * @throws SingleFileAndMonthlyShardsException if a table has both a single file and monthly shards
     * @throws TableWithoutPrimaryKeyException if a table with files has no primary key
     */
    @Override
    public Load startRepopulate()
            throws SQLException, IOException, ForeignKeyToMissingTableException, ForeignKeyCycleException,
            MissingDbDirectoryException, SingleFileAndMonthlyShardsException, TableWithoutPrimaryKeyException {
        loads.checkDataFolder();
        loads.recreateTables();
        return loads.planLoad();
    }

    /**
     * @throws ForeignKeyToMissingTableException if a foreign key references a table the database doesn't have
     * @throws ForeignKeyCycleException if the foreign keys form a cycle
     * @throws MissingDbDirectoryException if the data directory has no db folder
     * @throws SingleFileAndMonthlyShardsException if a table has both a single file and monthly shards
     * @throws TableWithoutPrimaryKeyException if a table with files has no primary key
     */
    @Override
    public Load startAddingData()
            throws SQLException, IOException, ForeignKeyToMissingTableException, ForeignKeyCycleException,
            MissingDbDirectoryException, SingleFileAndMonthlyShardsException, TableWithoutPrimaryKeyException {
        loads.checkDataFolder();
        if (!loads.hasTables()) {
            loads.recreateTables();
        }
        return loads.planLoad();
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
        Preconditions.checkNotNull(load, "TransitWeatherApplication.runNextStep: load must not be null");
        Preconditions.checkArgument(!load.finished(), "TransitWeatherApplication.runNextStep: load must not be finished");
        return loads.runNextStep(load);
    }

    private static void checkTransitWeatherApplication(QueryLogic queries, LoadLogic loads) {
        Preconditions.checkNotNull(queries, "TransitWeatherApplication: queries must not be null");
        Preconditions.checkNotNull(loads, "TransitWeatherApplication: loads must not be null");
    }
}
