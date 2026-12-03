package com.abc.bsp.extractor;

import com.abc.bsp.model.ExtractedTable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.Resource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CsvTableExtractorTest {

    private CsvTableExtractor extractor;

    @BeforeEach
    void setUp() {
        extractor = new CsvTableExtractor(new DefaultResourceLoader());
    }

    @Test
    void testExtractFromHeaderToEndOfFile() throws IOException {
        String csvData = "Bank Name,AU Small Finance Bank\n" +
                "Account No,123456789\n" +
                "Date,Description,Debit,Credit,Balance\n" +
                "01-Aug-2026,Opening Balance,,,27000.00\n" +
                "02-Aug-2026,Salary Transfer,,35000.00,62000.00\n" +
                "03-Aug-2026,Grocery Store,2000.00,,60000.00\n";

        Resource resource = new ByteArrayResource(csvData.getBytes(StandardCharsets.UTF_8));
        // Header starts at row 3 (1-based)
        List<ExtractedTable> tables = extractor.extract(resource, 3);

        assertNotNull(tables);
        assertEquals(1, tables.size());

        List<List<String>> rows = tables.getFirst().getRows();
        assertEquals(4, rows.size());

        // Row 1: Header
        assertEquals(List.of("Date", "Description", "Debit", "Credit", "Balance"), rows.get(0));
        // Row 2: First transaction
        assertEquals(List.of("01-Aug-2026", "Opening Balance", "", "", "27000.00"), rows.get(1));
        // Row 3: Second transaction
        assertEquals(List.of("02-Aug-2026", "Salary Transfer", "", "35000.00", "62000.00"), rows.get(2));
        // Row 4: Third transaction
        assertEquals(List.of("03-Aug-2026", "Grocery Store", "2000.00", "", "60000.00"), rows.get(3));
    }

    @Test
    void testExtractWithSpecifiedEndRow() throws IOException {
        String csvData = "Row1\n" +
                "Row2\n" +
                "HeaderCol1,HeaderCol2\n" +
                "Data1,Data2\n" +
                "Data3,Data4\n" +
                "Footer1,Footer2\n";

        Resource resource = new ByteArrayResource(csvData.getBytes(StandardCharsets.UTF_8));
        // Header at row 3, end at row 5 (inclusive)
        List<ExtractedTable> tables = extractor.extract(resource, 3, 5);

        assertNotNull(tables);
        assertEquals(1, tables.size());

        List<List<String>> rows = tables.getFirst().getRows();
        assertEquals(3, rows.size());
        assertEquals(List.of("HeaderCol1", "HeaderCol2"), rows.get(0));
        assertEquals(List.of("Data1", "Data2"), rows.get(1));
        assertEquals(List.of("Data3", "Data4"), rows.get(2));
    }

    @Test
    void testExtractWithQuotedValues() throws IOException {
        String csvData = "ID,Name,Description\n" +
                "1,\"Doe, John\",\"Software Engineer\"\n" +
                "2,\"Smith, Jane\",\"Product \"\"Lead\"\"\"\n";

        ByteArrayInputStream inputStream = new ByteArrayInputStream(csvData.getBytes(StandardCharsets.UTF_8));
        List<ExtractedTable> tables = extractor.extract(inputStream, 1);

        assertNotNull(tables);
        assertEquals(1, tables.size());

        List<List<String>> rows = tables.getFirst().getRows();
        assertEquals(3, rows.size());
        assertEquals(List.of("1", "Doe, John", "Software Engineer"), rows.get(1));
        assertEquals(List.of("2", "Smith, Jane", "Product \"Lead\""), rows.get(2));
    }

    @Test
    void testExtractEmptyCsv() throws IOException {
        String csvData = "";
        ByteArrayInputStream inputStream = new ByteArrayInputStream(csvData.getBytes(StandardCharsets.UTF_8));
        List<ExtractedTable> tables = extractor.extract(inputStream, 1);

        assertNotNull(tables);
        assertTrue(tables.isEmpty());
    }
}
