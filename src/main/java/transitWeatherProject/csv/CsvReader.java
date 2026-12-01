package transitWeatherProject.csv;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import transitWeatherProject.exceptions.CsvFormatException;

/**
 * Streams a comma-separated file whose first row names its columns. Every record
 * must have as many fields as the header.
 */
public final class CsvReader implements AutoCloseable {

    private final Path path;
    private final CsvRecordParser parser;
    private final Map<String, Integer> headerIndex = new HashMap<>();
    private final List<String> header;

    public CsvReader(Path path) throws IOException {
        this.path = path;
        this.parser = new CsvRecordParser(path);
        try {
            this.header = readHeader();
        } catch (IOException | RuntimeException e) {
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

    public int column(String name) {
        Integer index = headerIndex.get(name);
        if (index == null) {
            throw new CsvFormatException("CSV file " + path.getFileName() + " is missing required column '"
                    + name + "'. Found columns: " + header);
        }
        return index;
    }

    public long lineNumber() {
        return parser.recordStartLine();
    }

    public String[] next() throws IOException {
        String[] record = nextNonBlankRecord();
        if (record != null) {
            requireHeaderWidth(record);
        }
        return record;
    }

    private List<String> readHeader() throws IOException {
        String[] names = nextNonBlankRecord();
        if (names == null) {
            throw new CsvFormatException("CSV file has no header row: " + path);
        }
        List<String> columns = new ArrayList<>(names.length);
        for (String name : names) {
            String column = name.strip();
            registerColumn(column, columns.size());
            columns.add(column);
        }
        return Collections.unmodifiableList(columns);
    }

    private void registerColumn(String column, int index) {
        if (headerIndex.putIfAbsent(column, index) != null) {
            throw new CsvFormatException("CSV file has duplicate column '" + column + "': " + path);
        }
    }

    private String[] nextNonBlankRecord() throws IOException {
        String[] record;
        do {
            record = parser.readRecord();
        } while (record != null && isBlankLine(record));
        return record;
    }

    private static boolean isBlankLine(String[] record) {
        return record.length == 1 && record[0].isEmpty();
    }

    private void requireHeaderWidth(String[] record) {
        if (record.length != header.size()) {
            throw new CsvFormatException(path.getFileName() + " line " + lineNumber() + ": expected "
                    + header.size() + " fields but found " + record.length + ".");
        }
    }

    @Override
    public void close() throws IOException {
        parser.close();
    }
}
