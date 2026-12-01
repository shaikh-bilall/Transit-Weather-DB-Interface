package transitWeatherProject.logic;

import java.io.IOException;
import java.sql.SQLException;
import transitWeatherProject.csv.exceptions.DuplicateCsvColumnException;
import transitWeatherProject.csv.exceptions.MissingCsvHeaderException;
import transitWeatherProject.csv.exceptions.RowNarrowerThanHeaderException;
import transitWeatherProject.csv.exceptions.RowWiderThanHeaderException;
import transitWeatherProject.csv.exceptions.UnterminatedQuotedFieldException;
import transitWeatherProject.datafiles.exceptions.MissingDbDirectoryException;
import transitWeatherProject.datafiles.exceptions.SingleFileAndMonthlyShardsException;
import transitWeatherProject.loader.exceptions.MissingRequiredCsvColumnException;
import transitWeatherProject.loader.exceptions.TableWithoutPrimaryKeyException;
import transitWeatherProject.loader.exceptions.UnknownCsvColumnException;
import transitWeatherProject.logic.domain.Load;
import transitWeatherProject.schema.exceptions.ForeignKeyCycleException;
import transitWeatherProject.schema.exceptions.ForeignKeyToMissingTableException;

/**
 * Emptying the database and filling it from the pipeline's CSV files.
 *
 * <p>A load is planned first, so every file problem that can be found without
 * reading rows is found before anything is written. Rows whose primary key is
 * already in the database count as already present, so loading more data into a
 * populated database adds only what's new.
 */
public interface LoadLogic {

    /**
     * @throws ForeignKeyToMissingTableException if a foreign key references a table the database doesn't have
     * @throws ForeignKeyCycleException if the foreign keys form a cycle
     */
    boolean hasTables() throws SQLException, ForeignKeyToMissingTableException, ForeignKeyCycleException;

    void recreateTables() throws SQLException, IOException;

    /**
     * @throws ForeignKeyToMissingTableException if a foreign key references a table the database doesn't have
     * @throws ForeignKeyCycleException if the foreign keys form a cycle
     * @throws MissingDbDirectoryException if the data directory has no db folder
     * @throws SingleFileAndMonthlyShardsException if a table has both a single file and monthly shards
     */
    Load planLoad()
            throws SQLException, IOException, ForeignKeyToMissingTableException, ForeignKeyCycleException,
            MissingDbDirectoryException, SingleFileAndMonthlyShardsException;

    /**
     * @throws MissingCsvHeaderException if a file has no header row
     * @throws DuplicateCsvColumnException if a file's header names a column twice
     * @throws UnterminatedQuotedFieldException if a file ends inside a quoted field
     * @throws RowWiderThanHeaderException if a row has more fields than its header
     * @throws RowNarrowerThanHeaderException if a row has fewer fields than its header
     * @throws UnknownCsvColumnException if a file has a column its table doesn't have
     * @throws MissingRequiredCsvColumnException if a file lacks a column its table requires
     * @throws TableWithoutPrimaryKeyException if a table with files has no primary key
     */
    Load runNextStep(Load load)
            throws SQLException, IOException, MissingCsvHeaderException, DuplicateCsvColumnException,
            UnterminatedQuotedFieldException, RowWiderThanHeaderException, RowNarrowerThanHeaderException,
            UnknownCsvColumnException, MissingRequiredCsvColumnException, TableWithoutPrimaryKeyException;
}
