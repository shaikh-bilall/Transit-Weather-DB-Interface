package transitWeatherProject.logic.load.csv;

import com.google.common.base.Preconditions;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import transitWeatherProject.logic.load.csv.exceptions.UnterminatedQuotedFieldException;

/**
 * Splits a file into RFC 4180 records: quoted fields may contain commas, doubled
 * quotes and line breaks.
 */
final class CsvRecordParser implements AutoCloseable {

    private static final int BUFFER_SIZE = 1 << 20;
    private static final char BYTE_ORDER_MARK = '﻿';
    private static final int END_OF_FILE = -1;

    private final BufferedReader reader;
    private final StringBuilder field = new StringBuilder(64);
    private final List<String> fields = new ArrayList<>(16);
    private boolean inQuotes;
    private long recordStartLine;
    private long currentLine = 1;

    CsvRecordParser(Path path) throws IOException {
        Preconditions.checkNotNull(path, "CsvRecordParser: path must not be null");
        this.reader = new BufferedReader(Files.newBufferedReader(path, StandardCharsets.UTF_8), BUFFER_SIZE);
        skipByteOrderMark();
    }

    long recordStartLine() {
        return recordStartLine;
    }

    String[] readRecord() throws IOException, UnterminatedQuotedFieldException {
        startRecord();
        boolean sawAnything = false;
        int c;
        while ((c = reader.read()) != END_OF_FILE) {
            sawAnything = true;
            if (consume((char) c)) {
                return finishRecord();
            }
        }
        requireClosedQuotes();
        return sawAnything ? finishRecord() : null;
    }

    private void skipByteOrderMark() throws IOException {
        reader.mark(1);
        if (reader.read() != BYTE_ORDER_MARK) {
            reader.reset();
        }
    }

    private void startRecord() {
        fields.clear();
        field.setLength(0);
        inQuotes = false;
        recordStartLine = currentLine;
    }

    private boolean consume(char ch) throws IOException {
        if (inQuotes) {
            consumeQuoted(ch);
            return false;
        }
        return consumeUnquoted(ch);
    }

    private void consumeQuoted(char ch) throws IOException {
        if (ch == '"') {
            closeQuotesOrAppendEscapedQuote();
            return;
        }
        if (ch == '\n') {
            currentLine++;
        }
        field.append(ch);
    }

    private void closeQuotesOrAppendEscapedQuote() throws IOException {
        reader.mark(1);
        int next = reader.read();
        if (next == '"') {
            field.append('"');
            return;
        }
        inQuotes = false;
        if (next != END_OF_FILE) {
            reader.reset();
        }
    }

    private boolean consumeUnquoted(char ch) {
        switch (ch) {
            case '"' -> inQuotes = true;
            case ',' -> endField();
            case '\n' -> {
                currentLine++;
                return true;
            }
            case '\r' -> {
            }
            default -> field.append(ch);
        }
        return false;
    }

    private void endField() {
        fields.add(field.toString());
        field.setLength(0);
    }

    private String[] finishRecord() {
        endField();
        return fields.toArray(new String[0]);
    }

    private void requireClosedQuotes() throws UnterminatedQuotedFieldException {
        if (inQuotes) {
            throw new UnterminatedQuotedFieldException();
        }
    }

    @Override
    public void close() throws IOException {
        reader.close();
    }
}
