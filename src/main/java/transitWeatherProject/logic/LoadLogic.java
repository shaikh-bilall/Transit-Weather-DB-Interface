package transitWeatherProject.logic;

import transitWeatherProject.logic.domain.Load;
import transitWeatherProject.logic.exceptions.ForeignKeyCycleException;
import transitWeatherProject.logic.exceptions.ForeignKeyToMissingTableException;
import transitWeatherProject.logic.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.logic.exceptions.TableWithoutPrimaryKeyException;
import transitWeatherProject.logic.exceptions.UnknownCsvColumnException;
import transitWeatherProject.logic.load.csv.exceptions.DuplicateCsvColumnException;
import transitWeatherProject.logic.load.csv.exceptions.MissingCsvHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowNarrowerThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowWiderThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.UnterminatedQuotedFieldException;
import transitWeatherProject.logic.load.datafiles.exceptions.MissingDbDirectoryException;
import transitWeatherProject.logic.load.datafiles.exceptions.SingleFileAndMonthlyShardsException;

import java.io.IOException;
import java.sql.SQLException;

/**
 * Emptying the database and filling it from the pipeline's CSV files.
 */
public interface LoadLogic {

    /**
     * Checks that the data folder holds the tables' files.
     *
     * @throws MissingDbDirectoryException if the data folder has no db folder
     */
    void checkDataFolder()
        throws MissingDbDirectoryException;

    /**
     * @return {@code true} if the database has any tables
     */
    boolean hasTables()
        throws SQLException;

    /**
     * Drops every table and creates them again, empty.
     */
    void recreateTables()
        throws SQLException,
        IOException;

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
    Load planLoad()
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
