package transitWeatherProject.loader;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Streaming reader for the pipeline's comma-separated files (RFC 4180 quoting:
 * quoted fields may contain commas, doubled quotes and line breaks). A leading
 * UTF-8 byte-order mark, which the weather files carry, is ignored.
 */
public final class CsvReader implements AutoCloseable {

    private static final int BUFFER_SIZE = 1 << 20;

    private final Path path;
    private final BufferedReader reader;
    private final List<String> header;
    private final Map<String, Integer> headerIndex = new HashMap<>();
    private final StringBuilder field = new StringBuilder(64);
    private final List<String> row = new ArrayList<>(16);
    private long lineNumber;     // physical line where the current record started
    private long physicalLine = 1;

    public CsvReader(Path path) throws IOException {
        this.path = path;
        this.reader = new BufferedReader(
                Files.newBufferedReader(path, StandardCharsets.UTF_8), BUFFER_SIZE);
        reader.mark(1);
        if (reader.read() != '﻿') {
            reader.reset();
        }
        String[] first = next();
        if (first == null) {
            throw new LoadException("CSV file has no header row: " + path);
        }
        List<String> names = new ArrayList<>(first.length);
        for (String name : first) {
            String trimmed = name.strip();
            if (headerIndex.putIfAbsent(trimmed, names.size()) != null) {
                throw new LoadException("CSV file has duplicate column '" + trimmed + "': " + path);
            }
            names.add(trimmed);
        }
        this.header = Collections.unmodifiableList(names);
    }

    public Path path() {
        return path;
    }

    public List<String> header() {
        return header;
    }

    /** Index of a column the file must contain; fails fast if the header lacks it. */
    public int column(String name) {
        Integer index = headerIndex.get(name);
        if (index == null) {
            throw new LoadException("CSV file " + path.getFileName() + " is missing required column '"
                    + name + "'. Found columns: " + header);
        }
        return index;
    }

    /** Physical line number on which the most recently returned record started. */
    public long lineNumber() {
        return lineNumber;
    }

    /**
     * Returns the next record, or {@code null} at end of file. Blank lines are skipped.
     */
    public String[] next() throws IOException {
        while (true) {
            String[] record = readRecord();
            if (record == null) {
                return null;
            }
            if (record.length == 1 && record[0].isEmpty()) {
                continue;   // blank line
            }
            if (header != null && record.length != header.size()) {
                throw new LoadException(path.getFileName() + " line " + lineNumber + ": expected "
                        + header.size() + " fields but found " + record.length + ".");
            }
            return record;
        }
    }

    private String[] readRecord() throws IOException {
        row.clear();
        field.setLength(0);
        lineNumber = physicalLine;
        boolean inQuotes = false;
        boolean sawAnything = false;
        int c;
        while ((c = reader.read()) != -1) {
            sawAnything = true;
            char ch = (char) c;
            if (inQuotes) {
                if (ch == '"') {
                    reader.mark(1);
                    int peek = reader.read();
                    if (peek == '"') {
                        field.append('"');
                    } else {
                        inQuotes = false;
                        if (peek != -1) {
                            reader.reset();
                        }
                    }
                } else {
                    if (ch == '\n') {
                        physicalLine++;
                    }
                    field.append(ch);
                }
            } else if (ch == '"') {
                inQuotes = true;
            } else if (ch == ',') {
                row.add(field.toString());
                field.setLength(0);
            } else if (ch == '\n') {
                physicalLine++;
                return finishRecord();
            } else if (ch != '\r') {
                field.append(ch);
            }
        }
        if (inQuotes) {
            throw new LoadException(path.getFileName() + " line " + lineNumber
                    + ": unterminated quoted field at end of file.");
        }
        return sawAnything ? finishRecord() : null;
    }

    private String[] finishRecord() {
        row.add(field.toString());
        field.setLength(0);
        return row.toArray(new String[0]);
    }

    @Override
    public void close() throws IOException {
        reader.close();
    }
}
