package transitWeatherProject.logic.load.csv;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import transitWeatherProject.logic.load.csv.exceptions.DuplicateCsvColumnException;
import transitWeatherProject.logic.load.csv.exceptions.MissingCsvHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowNarrowerThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowWiderThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.UnterminatedQuotedFieldException;

/**
 * Streams a comma-separated file whose first row names its columns. Every record
 * must have as many fields as the header.
 */
public final class CsvReader implements AutoCloseable {

    private final Path path;
    private final CsvRecordParser parser;
    private final List<String> header;

    /**
     * @throws MissingCsvHeaderException if the file has no header row
     * @throws DuplicateCsvColumnException if the header names a column twice
     * @throws UnterminatedQuotedFieldException if the file ends inside a quoted header field
     */
    public CsvReader(Path path)
            throws IOException, MissingCsvHeaderException, DuplicateCsvColumnException,
            UnterminatedQuotedFieldException {
        Preconditions.checkNotNull(path, "CsvReader: path must not be null");
        this.path = path;
        this.parser = new CsvRecordParser(path);
        try {
            this.header = readHeader();
        } catch (IOException | MissingCsvHeaderException | DuplicateCsvColumnException
                 | UnterminatedQuotedFieldException | RuntimeException e) {
            parser.close();
            throw e;
        }
    }

    public Path path() {
        return path;
    }

    public List<String> header() {
        return header;
    }

    public long lineNumber() {
        return parser.recordStartLine();
    }

    /**
     * @throws RowWiderThanHeaderException if the record has more fields than the header
     * @throws RowNarrowerThanHeaderException if the record has fewer fields than the header
     * @throws UnterminatedQuotedFieldException if the file ends inside a quoted field
     */
    public String[] next()
            throws IOException, RowWiderThanHeaderException, RowNarrowerThanHeaderException,
            UnterminatedQuotedFieldException {
        String[] record = nextNonBlankRecord();
        if (record != null) {
            requireHeaderWidth(record);
        }
        return record;
    }

    private List<String> readHeader()
            throws IOException, MissingCsvHeaderException, DuplicateCsvColumnException,
            UnterminatedQuotedFieldException {
        String[] names = nextNonBlankRecord();
        if (names == null) {
            throw new MissingCsvHeaderException();
        }
        List<String> columns = new ArrayList<>(names.length);
        Set<String> seen = new HashSet<>();
        for (String name : names) {
            String column = name.strip();
            if (!seen.add(column)) {
                throw new DuplicateCsvColumnException();
            }
            columns.add(column);
        }
        return Collections.unmodifiableList(columns);
    }

    private String[] nextNonBlankRecord() throws IOException, UnterminatedQuotedFieldException {
        String[] record;
        do {
            record = parser.readRecord();
        } while (record != null && isBlankLine(record));
        return record;
    }

    private static boolean isBlankLine(String[] record) {
        return record.length == 1 && record[0].isEmpty();
    }

    private void requireHeaderWidth(String[] record)
            throws RowWiderThanHeaderException, RowNarrowerThanHeaderException {
        if (record.length > header.size()) {
            throw new RowWiderThanHeaderException();
        }
        if (record.length < header.size()) {
            throw new RowNarrowerThanHeaderException();
        }
    }

    @Override
    public void close() throws IOException {
        parser.close();
    }
}
