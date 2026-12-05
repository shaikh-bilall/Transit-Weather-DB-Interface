package transitWeatherProject.logic.load.csv;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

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
import java.util.stream.Stream;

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

    // name, the first record of a file with header A,B,C, expected fields
    static Stream<Arguments> quotedFields() {
        return Stream.of(
            Arguments.of("embedded comma",
                "\"x, y\",b,c",
                new String[]{"x, y", "b", "c"}),
            Arguments.of("doubled quotes",
                "a,\"say \"\"hi\"\"\",c",
                new String[]{"a", "say \"hi\"", "c"}),
            Arguments.of("line break",
                "a,b,\"two\nlines\"",
                new String[]{"a", "b", "two\nlines"}),
            Arguments.of("empty quoted field",
                "a,\"\",c",
                new String[]{"a", "", "c"})
        );
    }

    @ParameterizedTest(name = "quoted field: {0}")
    @MethodSource("quotedFields")
    void readsQuotedFields(
        final String name,
        final String record,
        final String[] expected
    )
        throws Exception
    {
        try (CsvReader csv = new CsvReader(write("A,B,C\n" + record + "\n"))) {
            assertArrayEquals(expected, csv.next());
        }
    }

    @Test
    void aFileWithOnlyAHeaderHasNoRecords()
        throws Exception
    {
        try (CsvReader csv = new CsvReader(write("A,B\n"))) {
            assertEquals(List.of("A", "B"), csv.header());
            assertNull(csv.next());
        }
    }

    @Test
    void reportsTheFileItReads()
        throws Exception
    {
        final Path file = write("A\n1\n");

        try (CsvReader csv = new CsvReader(file)) {
            assertEquals(file, csv.path());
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

    // name, file content, expected exception
    static Stream<Arguments> malformedHeaders() {
        return Stream.of(
            Arguments.of("duplicate column", "A,A\n1,2\n", DuplicateCsvColumnException.class),
            Arguments.of("empty file", "", MissingCsvHeaderException.class),
            Arguments.of("blank lines only", "\n\n", MissingCsvHeaderException.class),
            Arguments.of("unterminated quote", "\"A,B\n", UnterminatedQuotedFieldException.class)
        );
    }

    @ParameterizedTest(name = "rejects header: {0}")
    @MethodSource("malformedHeaders")
    void rejectsAMalformedHeader(
        final String name,
        final String content,
        final Class<? extends Exception> expected
    )
        throws Exception
    {
        final Path file = write(content);

        assertThrows(
            expected,
            () -> new CsvReader(file).close()
        );
    }

    // name, file content, expected exception
    static Stream<Arguments> malformedRows() {
        return Stream.of(
            Arguments.of("wider than the header", "A,B\n1,2,3\n", RowWiderThanHeaderException.class),
            Arguments.of("narrower than the header", "A,B,C\n1,2\n", RowNarrowerThanHeaderException.class),
            Arguments.of("unterminated quote", "A\n\"open\n", UnterminatedQuotedFieldException.class)
        );
    }

    @ParameterizedTest(name = "rejects row: {0}")
    @MethodSource("malformedRows")
    void rejectsAMalformedRow(
        final String name,
        final String content,
        final Class<? extends Exception> expected
    )
        throws Exception
    {
        try (CsvReader csv = new CsvReader(write(content))) {
            assertThrows(expected, csv::next);
        }
    }
}
