package transitWeatherProject.app;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.LoadLogic;
import transitWeatherProject.logic.QueryLogic;
import transitWeatherProject.logic.domain.DataPeriod;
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

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * The {@link Application} of the transit and weather database.
 */
public final class TransitWeatherApplication implements Application {

    private final QueryLogic queries;
    private final LoadLogic loads;

    /**
     * Starts the application over its query and load logic.
     *
     * @param queries the query logic
     * @param loads   the load logic
     */
    public TransitWeatherApplication(
        final QueryLogic queries,
        final LoadLogic loads
    ) {
        checkTransitWeatherApplication(queries, loads);

        this.queries = queries;
        this.loads = loads;
    }

    /**
     * @return the predefined queries, in menu order
     */
    @Override
    public List<QueryEntry> predefinedQueries()
        throws IOException
    {
        return queries.predefinedQueries();
    }

    /**
     * @return the queries that browse each table, in menu order
     */
    @Override
    public List<QueryEntry> browseQueries()
        throws IOException
    {
        return queries.browseQueries();
    }

    /**
     * Opens a query with its default values.
     *
     * @param entry the query's menu entry
     * @return the query, ready to change and run
     */
    @Override
    public PreparedQuery open(
        final QueryEntry entry
    )
        throws SQLException,
        IOException
    {
        Preconditions.checkNotNull(
            entry,
            "TransitWeatherApplication.open: entry must not be null"
        );

        return queries.prepare(entry.id());
    }

    /**
     * Sets one parameter of a query from what the user typed.
     *
     * @param query     the query
     * @param parameter the zero-based index of the parameter
     * @param input     what the user typed
     * @return a new query with the parameter set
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
    public PreparedQuery enter(
        final PreparedQuery query,
        final int parameter,
        final String input
    )
        throws SQLException,
        ValueNotADateException,
        ValueNotATimeException,
        ValueNotAWholeNumberException,
        ValueNotADecimalNumberException,
        ValueBelowMinimumException,
        ValueAboveMaximumException,
        StartDateAfterEndDateException,
        EndDateBeforeStartDateException,
        ValueNotInDataException,
        StartDateAfterDataException,
        EndDateBeforeDataException
    {
        Preconditions.checkNotNull(
            query,
            "TransitWeatherApplication.enter: query must not be null"
        );
        Preconditions.checkElementIndex(
            parameter,
            query.parameters().size(),
            "TransitWeatherApplication.enter: parameter"
        );
        Preconditions.checkNotNull(
            input,
            "TransitWeatherApplication.enter: input must not be null"
        );

        return queries.withInput(query, parameter, input);
    }

    /**
     * Lists the values a text parameter may take.
     *
     * @param parameter the parameter
     * @param limit     the most values to list
     * @return the values, in order
     */
    @Override
    public List<String> knownValues(
        final ParameterSpec parameter,
        final int limit
    )
        throws SQLException
    {
        Preconditions.checkNotNull(
            parameter,
            "TransitWeatherApplication.knownValues: parameter must not be null"
        );

        return queries.knownValues(parameter, limit);
    }

    /**
     * Finds the first or last date in the data for a date parameter.
     *
     * @param parameter the parameter
     * @param last      {@code true} for the last date, {@code false} for the first
     * @return the date, or {@code null} if the data has none
     */
    @Override
    public Object dataEnd(
        final ParameterSpec parameter,
        final boolean last
    )
        throws SQLException
    {
        Preconditions.checkNotNull(
            parameter,
            "TransitWeatherApplication.dataEnd: parameter must not be null"
        );

        return queries.dataEnd(parameter, last);
    }

    /**
     * Finds the period the database has data for.
     *
     * @return the period, or empty if the database has no data yet
     */
    @Override
    public Optional<DataPeriod> dataPeriod()
        throws SQLException
    {
        return queries.dataPeriod();
    }

    /**
     * Runs a query.
     *
     * @param query the query, with its current values
     * @return the first rows of its result
     */
    @Override
    public QueryResult run(
        final PreparedQuery query
    )
        throws SQLException
    {
        Preconditions.checkNotNull(
            query,
            "TransitWeatherApplication.run: query must not be null"
        );

        return queries.run(query);
    }

    /**
     * Creates the tables, empty, if the database has none.
     */
    @Override
    public void createTablesIfMissing()
        throws SQLException,
        IOException
    {
        if (!loads.hasTables()) {
            loads.recreateTables();
        }
    }

    /**
     * Deletes every row, leaving the tables empty.
     */
    @Override
    public void deleteAllData()
        throws SQLException,
        IOException
    {
        loads.recreateTables();
    }

    /**
     * Empties the database and plans a load of every table from the data folder.
     *
     * @return the load, with no steps run yet
     * @throws ForeignKeyToMissingTableException if a foreign key references a table the database doesn't have
     * @throws ForeignKeyCycleException if the foreign keys form a cycle
     * @throws MissingDbDirectoryException if the data folder has no db folder
     * @throws SingleFileAndMonthlyShardsException if a table has both a single file and monthly files
     * @throws TableWithoutPrimaryKeyException if a table with files has no primary key
     */
    @Override
    public Load startRepopulate()
        throws SQLException,
        IOException,
        ForeignKeyToMissingTableException,
        ForeignKeyCycleException,
        MissingDbDirectoryException,
        SingleFileAndMonthlyShardsException,
        TableWithoutPrimaryKeyException
    {
        loads.checkDataFolder();
        loads.recreateTables();
        return loads.planLoad();
    }

    /**
     * Plans a load of every table from the data folder into the data already there.
     *
     * @return the load, with no steps run yet
     * @throws ForeignKeyToMissingTableException if a foreign key references a table the database doesn't have
     * @throws ForeignKeyCycleException if the foreign keys form a cycle
     * @throws MissingDbDirectoryException if the data folder has no db folder
     * @throws SingleFileAndMonthlyShardsException if a table has both a single file and monthly files
     * @throws TableWithoutPrimaryKeyException if a table with files has no primary key
     */
    @Override
    public Load startAddingData()
        throws SQLException,
        IOException,
        ForeignKeyToMissingTableException,
        ForeignKeyCycleException,
        MissingDbDirectoryException,
        SingleFileAndMonthlyShardsException,
        TableWithoutPrimaryKeyException
    {
        loads.checkDataFolder();
        if (!loads.hasTables()) {
            loads.recreateTables();
        }
        return loads.planLoad();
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
            "TransitWeatherApplication.runNextStep: load must not be null"
        );
        Preconditions.checkArgument(
            !load.finished(),
            "TransitWeatherApplication.runNextStep: load must not be finished"
        );

        return loads.runNextStep(load);
    }

    // Checks that the query and load logic are given.
    private static void checkTransitWeatherApplication(
        final QueryLogic queries,
        final LoadLogic loads
    ) {
        Preconditions.checkNotNull(
            queries,
            "TransitWeatherApplication: queries must not be null"
        );
        Preconditions.checkNotNull(
            loads,
            "TransitWeatherApplication: loads must not be null"
        );
    }
}
