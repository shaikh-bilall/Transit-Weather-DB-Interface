package transitWeatherProject.app;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import transitWeatherProject.logic.domain.Load;
import transitWeatherProject.logic.domain.PreparedQuery;
import transitWeatherProject.logic.domain.QueryEntry;
import transitWeatherProject.logic.domain.QueryResult;
import transitWeatherProject.logic.exceptions.ForeignKeyCycleException;
import transitWeatherProject.logic.exceptions.ForeignKeyToMissingTableException;
import transitWeatherProject.logic.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.logic.exceptions.TableWithoutPrimaryKeyException;
import transitWeatherProject.logic.exceptions.UnknownCsvColumnException;
import transitWeatherProject.logic.exceptions.ValueAboveMaximumException;
import transitWeatherProject.logic.exceptions.ValueBelowMinimumException;
import transitWeatherProject.logic.exceptions.ValueNotADateException;
import transitWeatherProject.logic.exceptions.ValueNotADecimalNumberException;
import transitWeatherProject.logic.exceptions.ValueNotATimeException;
import transitWeatherProject.logic.exceptions.ValueNotAWholeNumberException;
import transitWeatherProject.logic.load.csv.exceptions.DuplicateCsvColumnException;
import transitWeatherProject.logic.load.csv.exceptions.MissingCsvHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowNarrowerThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowWiderThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.UnterminatedQuotedFieldException;
import transitWeatherProject.logic.load.datafiles.exceptions.MissingDbDirectoryException;
import transitWeatherProject.logic.load.datafiles.exceptions.SingleFileAndMonthlyShardsException;

/**
 * What a person can do with the database: run a predefined query or browse a table
 * with values of their choosing, delete all data, and repopulate it. They never
 * write SQL.
 *
 * <p>A query is opened with its defaults, its parameters are changed one at a time
 * so a bad value can be asked for again on its own, and then it's run.
 *
 * <p>A load is started, then run one step at a time until it's finished, so the
 * person sees progress between steps of a load that can take many minutes.
 */
public interface Application {

    List<QueryEntry> predefinedQueries() throws IOException;

    List<QueryEntry> browseQueries() throws IOException;

    PreparedQuery open(QueryEntry entry) throws SQLException, IOException;

    /**
     * @throws ValueNotADateException if the parameter is a date and the input isn't one
     * @throws ValueNotATimeException if the parameter is a time and the input isn't one
     * @throws ValueNotAWholeNumberException if the parameter is an integer and the input isn't one
     * @throws ValueNotADecimalNumberException if the parameter is a decimal and the input isn't a number
     * @throws ValueBelowMinimumException if the number is below the parameter's minimum
     * @throws ValueAboveMaximumException if the number is above the parameter's maximum
     */
    PreparedQuery enter(PreparedQuery query, int parameter, String input)
            throws ValueNotADateException, ValueNotATimeException, ValueNotAWholeNumberException,
            ValueNotADecimalNumberException, ValueBelowMinimumException, ValueAboveMaximumException;

    QueryResult run(PreparedQuery query) throws SQLException;

    /**
     * A new database starts with empty tables, so every query can run before the
     * first load.
     */
    void createTablesIfMissing() throws SQLException, IOException;

    void deleteAllData() throws SQLException, IOException;

    /**
     * @throws ForeignKeyToMissingTableException if a foreign key references a table the database doesn't have
     * @throws ForeignKeyCycleException if the foreign keys form a cycle
     * @throws MissingDbDirectoryException if the data directory has no db folder
     * @throws SingleFileAndMonthlyShardsException if a table has both a single file and monthly shards
     * @throws TableWithoutPrimaryKeyException if a table with files has no primary key
     */
    Load startRepopulate()
            throws SQLException, IOException, ForeignKeyToMissingTableException, ForeignKeyCycleException,
            MissingDbDirectoryException, SingleFileAndMonthlyShardsException, TableWithoutPrimaryKeyException;

    /**
     * @throws ForeignKeyToMissingTableException if a foreign key references a table the database doesn't have
     * @throws ForeignKeyCycleException if the foreign keys form a cycle
     * @throws MissingDbDirectoryException if the data directory has no db folder
     * @throws SingleFileAndMonthlyShardsException if a table has both a single file and monthly shards
     * @throws TableWithoutPrimaryKeyException if a table with files has no primary key
     */
    Load startAddingData()
            throws SQLException, IOException, ForeignKeyToMissingTableException, ForeignKeyCycleException,
            MissingDbDirectoryException, SingleFileAndMonthlyShardsException, TableWithoutPrimaryKeyException;

    /**
     * @throws MissingCsvHeaderException if a file has no header row
     * @throws DuplicateCsvColumnException if a file's header names a column twice
     * @throws UnterminatedQuotedFieldException if a file ends inside a quoted field
     * @throws RowWiderThanHeaderException if a row has more fields than its header
     * @throws RowNarrowerThanHeaderException if a row has fewer fields than its header
     * @throws UnknownCsvColumnException if a file has a column its table doesn't have
     * @throws MissingRequiredCsvColumnException if a file lacks a column its table requires
     */
    Load runNextStep(Load load)
            throws SQLException, IOException, MissingCsvHeaderException, DuplicateCsvColumnException,
            UnterminatedQuotedFieldException, RowWiderThanHeaderException, RowNarrowerThanHeaderException,
            UnknownCsvColumnException, MissingRequiredCsvColumnException;
}
