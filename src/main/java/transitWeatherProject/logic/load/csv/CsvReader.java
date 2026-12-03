package transitWeatherProject.logic.load.csv;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.load.csv.exceptions.DuplicateCsvColumnException;
import transitWeatherProject.logic.load.csv.exceptions.MissingCsvHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowNarrowerThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowWiderThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.UnterminatedQuotedFieldException;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Reads a CSV file whose first row names its columns, one record at a time.
 */
public final class CsvReader implements AutoCloseable {

    private final Path path;
    private final CsvRecordParser parser;
    private final List<String> header;

    /**
     * Opens a CSV file and reads its header.
     *
     * @param path the file to read
     * @throws MissingCsvHeaderException if the file has no header row
     * @throws DuplicateCsvColumnException if the header names a column twice
     * @throws UnterminatedQuotedFieldException if the file ends inside a quoted header field
     */
    public CsvReader(
        final Path path
    )
        throws IOException,
        MissingCsvHeaderException,
        DuplicateCsvColumnException,
        UnterminatedQuotedFieldException
    {
        Preconditions.checkNotNull(
            path,
            "CsvReader: path must not be null"
        );

        this.path = path;
        this.parser = new CsvRecordParser(path);
        try {
            this.header = readHeader();
        } catch (
            IOException |
            MissingCsvHeaderException |
            DuplicateCsvColumnException |
            UnterminatedQuotedFieldException |
            RuntimeException e
        ) {
            parser.close();
            throw e;
        }
    }

    /**
     * @return the file being read
     */
    public Path path() {
        return path;
    }

    /**
     * @return the column names, in order
     */
    public List<String> header() {
        return header;
    }

    /**
     * @return the line the last record read starts on
     */
    public long lineNumber() {
        return parser.recordStartLine();
    }

    /**
     * Reads the next record.
     *
     * @return the record's fields, one per column, or {@code null} at the end of the file
     * @throws RowWiderThanHeaderException if the record has more fields than the header
     * @throws RowNarrowerThanHeaderException if the record has fewer fields than the header
     * @throws UnterminatedQuotedFieldException if the file ends inside a quoted field
     */
    public String[] next()
        throws IOException,
        RowWiderThanHeaderException,
        RowNarrowerThanHeaderException,
        UnterminatedQuotedFieldException
    {
        final String[] record = nextNonBlankRecord();
        if (record != null) {
            requireHeaderWidth(record);
        }
        return record;
    }

    /**
     * Closes the file.
     */
    @Override
    public void close()
        throws IOException
    {
        parser.close();
    }

    // Reads the column names from the first record.
    private List<String> readHeader()
        throws IOException,
        MissingCsvHeaderException,
        DuplicateCsvColumnException,
        UnterminatedQuotedFieldException
    {
        final String[] names = nextNonBlankRecord();
        if (names == null) {
            throw new MissingCsvHeaderException();
        }

        final List<String> columns = new ArrayList<>(names.length);
        final Set<String> seen = new HashSet<>();
        for (String name : names) {
            final String column = name.strip();
            if (!seen.add(column)) {
                throw new DuplicateCsvColumnException();
            }
            columns.add(column);
        }

        return Collections.unmodifiableList(columns);
    }

    // Returns the next record that isn't a blank line.
    private String[] nextNonBlankRecord()
        throws IOException,
        UnterminatedQuotedFieldException
    {
        String[] record;
        do {
            record = parser.readRecord();
        } while (
            record != null &&
            isBlankLine(record)
        );
        return record;
    }

    // Tells whether a record came from a blank line.
    private static boolean isBlankLine(
        final String[] record
    ) {
        return record.length == 1 && record[0].isEmpty();
    }

    // Checks that a record has one field per column.
    private void requireHeaderWidth(
        final String[] record
    )
        throws RowWiderThanHeaderException,
        RowNarrowerThanHeaderException
    {
        if (record.length > header.size()) {
            throw new RowWiderThanHeaderException();
        }
        if (record.length < header.size()) {
            throw new RowNarrowerThanHeaderException();
        }
    }
}
