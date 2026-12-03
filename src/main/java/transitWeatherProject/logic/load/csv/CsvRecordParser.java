package transitWeatherProject.logic.load.csv;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.load.csv.exceptions.UnterminatedQuotedFieldException;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Splits a CSV file into records.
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

    /**
     * Opens a CSV file.
     *
     * @param path the file to read
     */
    CsvRecordParser(
        final Path path
    )
        throws IOException
    {
        Preconditions.checkNotNull(
            path,
            "CsvRecordParser: path must not be null"
        );

        this.reader = new BufferedReader(
            Files.newBufferedReader(path, StandardCharsets.UTF_8),
            BUFFER_SIZE
        );
        skipByteOrderMark();
    }

    /**
     * @return the line the last record read starts on
     */
    long recordStartLine() {
        return recordStartLine;
    }

    /**
     * Reads the next record.
     *
     * @return the record's fields, or {@code null} at the end of the file
     * @throws UnterminatedQuotedFieldException if the file ends inside a quoted field
     */
    String[] readRecord()
        throws IOException,
        UnterminatedQuotedFieldException
    {
        startRecord();

        boolean sawAnything = false;
        boolean recordEnded = false;
        int c;
        while (
            !recordEnded &&
            (c = reader.read()) != END_OF_FILE
        ) {
            sawAnything = true;
            recordEnded = consume((char) c);
        }

        final String[] record;
        if (recordEnded) {
            record = finishRecord();
        } else {
            requireClosedQuotes();
            record = (sawAnything) ? finishRecord() : null;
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
        reader.close();
    }

    // Skips the byte order mark at the start of the file, if there is one.
    private void skipByteOrderMark()
        throws IOException
    {
        reader.mark(1);
        if (reader.read() != BYTE_ORDER_MARK) {
            reader.reset();
        }
    }

    // Clears the state left by the previous record.
    private void startRecord() {
        fields.clear();
        field.setLength(0);
        inQuotes = false;
        recordStartLine = currentLine;
    }

    // Takes one character of the record and tells whether it ended the record.
    private boolean consume(
        final char ch
    )
        throws IOException
    {
        final boolean recordEnded;
        if (inQuotes) {
            consumeQuoted(ch);
            recordEnded = false;
        } else {
            recordEnded = consumeUnquoted(ch);
        }
        return recordEnded;
    }

    // Takes one character inside a quoted field.
    private void consumeQuoted(
        final char ch
    )
        throws IOException
    {
        if (ch == '"') {
            closeQuotesOrAppendEscapedQuote();
        } else {
            if (ch == '\n') {
                currentLine++;
            }
            field.append(ch);
        }
    }

    // Tells apart a quote that ends a quoted field from a doubled quote inside it.
    private void closeQuotesOrAppendEscapedQuote()
        throws IOException
    {
        reader.mark(1);
        final int next = reader.read();
        if (next == '"') {
            field.append('"');
        } else {
            inQuotes = false;
            if (next != END_OF_FILE) {
                reader.reset();
            }
        }
    }

    // Takes one character outside a quoted field and tells whether it ended the record.
    private boolean consumeUnquoted(
        final char ch
    ) {
        boolean recordEnded = false;
        switch (ch) {
            case '"' -> inQuotes = true;
            case ',' -> endField();
            case '\n' -> {
                currentLine++;
                recordEnded = true;
            }
            case '\r' -> {
            }
            default -> field.append(ch);
        }
        return recordEnded;
    }

    // Ends the current field.
    private void endField() {
        fields.add(field.toString());
        field.setLength(0);
    }

    // Ends the record and returns its fields.
    private String[] finishRecord() {
        endField();
        return fields.toArray(new String[0]);
    }

    // Checks that the file didn't end inside a quoted field.
    private void requireClosedQuotes()
        throws UnterminatedQuotedFieldException
    {
        if (inQuotes) {
            throw new UnterminatedQuotedFieldException();
        }
    }
}
