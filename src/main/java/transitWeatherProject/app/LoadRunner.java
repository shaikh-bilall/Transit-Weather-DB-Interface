package transitWeatherProject.app;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.io.PrintStream;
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
import transitWeatherProject.schema.exceptions.ForeignKeyCycleException;
import transitWeatherProject.schema.exceptions.ForeignKeyToMissingTableException;

/**
 * Runs the load, telling the person what went wrong if their data or database stops it.
 */
final class LoadRunner {

    private final PrintStream out;
    private final PrintStream err;

    LoadRunner(PrintStream out, PrintStream err) {
        Preconditions.checkNotNull(out, "LoadRunner: out must not be null");
        Preconditions.checkNotNull(err, "LoadRunner: err must not be null");
        this.out = out;
        this.err = err;
    }

    boolean run(LoaderOptions options) {
        try {
            new LoadCommand(out).run(options);
            return true;
        } catch (MissingDbDirectoryException e) {
            return fail("The data directory has no db folder. Copy the pipeline's data/db/ folder into it.");
        } catch (SingleFileAndMonthlyShardsException e) {
            return fail("A table has both a single CSV file and monthly shards; keep one or the other.");
        } catch (MissingCsvHeaderException e) {
            return fail("A CSV file has no header row.");
        } catch (DuplicateCsvColumnException e) {
            return fail("A CSV header names the same column twice.");
        } catch (UnterminatedQuotedFieldException e) {
            return fail("A CSV file ends inside a quoted field.");
        } catch (RowWiderThanHeaderException e) {
            return fail("A CSV row has more fields than its header.");
        } catch (RowNarrowerThanHeaderException e) {
            return fail("A CSV row has fewer fields than its header.");
        } catch (UnknownCsvColumnException e) {
            return fail("A CSV file has a column its table doesn't have.");
        } catch (MissingRequiredCsvColumnException e) {
            return fail("A CSV file lacks a column its table requires.");
        } catch (TableWithoutPrimaryKeyException e) {
            return fail("A table in the database has no primary key.");
        } catch (ForeignKeyToMissingTableException e) {
            return fail("A foreign key in the database references a table that doesn't exist.");
        } catch (ForeignKeyCycleException e) {
            return fail("The database's foreign keys form a cycle.");
        } catch (SQLException | IOException e) {
            return fail(e.getMessage());
        }
    }

    private boolean fail(String problem) {
        err.println("Load failed: " + problem);
        return false;
    }
}
