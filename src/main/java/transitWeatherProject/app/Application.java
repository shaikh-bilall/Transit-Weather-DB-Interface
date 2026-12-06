package transitWeatherProject.app;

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
 * What the user can do with the database: run a predefined query, browse a table,
 * delete all data, and fill it from the pipeline's files.
 */
public interface Application {

    /**
     * @return the predefined queries, in menu order
     */
    List<QueryEntry> predefinedQueries()
        throws IOException;

    /**
     * @return the queries that browse each table, in menu order
     */
    List<QueryEntry> browseQueries()
        throws IOException;

    /**
     * Opens a query with its default values.
     *
     * @param entry the query's menu entry
     * @return the query, ready to change and run
     */
    PreparedQuery open(
        final QueryEntry entry
    )
        throws SQLException,
        IOException;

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
    PreparedQuery enter(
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
        EndDateBeforeDataException;

    /**
     * Lists the values a text parameter may take.
     *
     * @param parameter the parameter
     * @param limit     the most values to list
     * @return the values, in order
     */
    List<String> knownValues(
        final ParameterSpec parameter,
        final int limit
    )
        throws SQLException;

    /**
     * Finds the first or last date in the data for a date parameter.
     *
     * @param parameter the parameter
     * @param last      {@code true} for the last date, {@code false} for the first
     * @return the date, or {@code null} if the data has none
     */
    Object dataEnd(
        final ParameterSpec parameter,
        final boolean last
    )
        throws SQLException;

    /**
     * Finds the period the database has data for.
     *
     * @return the period, or empty if the database has no data yet
     */
    Optional<DataPeriod> dataPeriod()
        throws SQLException;

    /**
     * Runs a query.
     *
     * @param query the query, with its current values
     * @return the first rows of its result
     */
    QueryResult run(
        final PreparedQuery query
    )
        throws SQLException;

    /**
     * Creates the tables, empty, if the database has none.
     */
    void createTablesIfMissing()
        throws SQLException,
        IOException;

    /**
     * Deletes every row, leaving the tables empty.
     */
    void deleteAllData()
        throws SQLException,
        IOException;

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
    Load startRepopulate()
        throws SQLException,
        IOException,
        ForeignKeyToMissingTableException,
        ForeignKeyCycleException,
        MissingDbDirectoryException,
        SingleFileAndMonthlyShardsException,
        TableWithoutPrimaryKeyException;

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
    Load startAddingData()
        throws SQLException,
        IOException,
        ForeignKeyToMissingTableException,
        ForeignKeyCycleException,
        MissingDbDirectoryException,
        SingleFileAndMonthlyShardsException,
        TableWithoutPrimaryKeyException;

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
    Load runNextStep(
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
        MissingRequiredCsvColumnException;
}
