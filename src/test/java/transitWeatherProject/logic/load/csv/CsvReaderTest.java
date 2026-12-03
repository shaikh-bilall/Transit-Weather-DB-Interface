package transitWeatherProject.logic.load.csv;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import transitWeatherProject.logic.load.csv.exceptions.DuplicateCsvColumnException;
import transitWeatherProject.logic.load.csv.exceptions.MissingCsvHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowNarrowerThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.RowWiderThanHeaderException;
import transitWeatherProject.logic.load.csv.exceptions.UnterminatedQuotedFieldException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CsvReaderTest {

    @TempDir
    Path dir;

    // Writes a CSV file with the given content.
    private Path write(
        final String content
    )
        throws IOException
    {
        final Path file = dir.resolve("t.csv");
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }

    // ---------- well-formed files ----------

    @Test
    void readsHeaderAndRows()
        throws Exception
    {
        try (CsvReader csv = new CsvReader(write("A,B\n1,2\n3,4\n"))) {
            assertEquals(List.of("A", "B"), csv.header());
            assertArrayEquals(new String[]{"1", "2"}, csv.next());
            assertArrayEquals(new String[]{"3", "4"}, csv.next());
            assertNull(csv.next());
        }
    }

    @Test
    void handlesQuotesEmbeddedCommasNewlinesAndDoubledQuotes()
        throws Exception
    {
        try (CsvReader csv = new CsvReader(write("A,B,C\n\"x, y\",\"say \"\"hi\"\"\",\"two\nlines\"\n"))) {
            assertArrayEquals(new String[]{"x, y", "say \"hi\"", "two\nlines"}, csv.next());
        }
    }

    @Test
    void ignoresByteOrderMarkCarriageReturnsAndBlankLines()
        throws Exception
    {
        try (CsvReader csv = new CsvReader(write("﻿A,B\r\n\r\n1,\r\n"))) {
            assertEquals(List.of("A", "B"), csv.header());
            assertArrayEquals(new String[]{"1", ""}, csv.next());
            assertNull(csv.next());
        }
    }

    @Test
    void reportsThePhysicalLineARecordStartsOn()
        throws Exception
    {
        try (CsvReader csv = new CsvReader(write("A,B\n\"multi\nline\",1\n\n2,3\n"))) {
            csv.next();
            assertEquals(2, csv.lineNumber());
            csv.next();
            assertEquals(5, csv.lineNumber());
        }
    }

    // ---------- malformed files ----------

    @Test
    void rejectsARowWiderThanTheHeader()
        throws Exception
    {
        try (CsvReader csv = new CsvReader(write("A,B\n1,2,3\n"))) {
            assertThrows(RowWiderThanHeaderException.class, csv::next);
        }
    }

    @Test
    void rejectsARowNarrowerThanTheHeader()
        throws Exception
    {
        try (CsvReader csv = new CsvReader(write("A,B,C\n1,2\n"))) {
            assertThrows(RowNarrowerThanHeaderException.class, csv::next);
        }
    }

    @Test
    void rejectsDuplicateHeaderNames() {
        assertThrows(
            DuplicateCsvColumnException.class,
            () -> new CsvReader(write("A,A\n1,2\n")).close()
        );
    }

    @Test
    void rejectsAnEmptyFile() {
        assertThrows(
            MissingCsvHeaderException.class,
            () -> new CsvReader(write("")).close()
        );
    }

    @Test
    void rejectsAnUnterminatedQuote()
        throws Exception
    {
        try (CsvReader csv = new CsvReader(write("A\n\"open\n"))) {
            assertThrows(UnterminatedQuotedFieldException.class, csv::next);
        }
    }
}
