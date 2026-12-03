package com.abc.bsp.pipeline;

import com.abc.bsp.extractor.CsvTableExtractor;
import com.abc.bsp.model.ExpenseRecord;
import com.abc.bsp.model.ExtractedTable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.DefaultResourceLoader;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExpenseExtractorTest {

    private ExpenseExtractor extractor;

    @BeforeEach
    void setUp() {
        CsvTableExtractor csvTableExtractor = new CsvTableExtractor(new DefaultResourceLoader());
        extractor = new ExpenseExtractor(csvTableExtractor, new ByteArrayResource(new byte[0]), 1, null);
    }

    @Test
    void testExtractFromTable() {
        List<List<String>> rows = List.of(
                List.of("Transaction Date", "Value Date", "Description/Narration", "Cheque/ Reference No.", "Debit (INR)", "Credit (INR)", "Balance (INR)"),
                // Row 1: Credit row (should be ignored)
                List.of("02 Aug 2026", "02 Aug 2026", "IMPS-621409901070 -JOHN DOE -UTIB -IMPS", "621409901070", "-", "35,000.00", "62,002.18"),
                // Row 2: UPI Debit row
                List.of("02 Aug 2026", "02 Aug 2026", "UPI/DR/125723286955/CITY MEAT SHOP/UTIB/000000000001/PAYMENT", "REF958265F2", "500.00", "-", "61,292.18"),
                // Row 3: Dash debit (should be ignored)
                List.of("02 Aug 2026", "02 Aug 2026", "SOME INFO", "REF123", "-", "-", "61,292.18"),
                // Row 4: Total row (should be ignored)
                List.of("Total", "", "", "", "500.00", "35,000.00", "")
        );

        ExtractedTable table = new ExtractedTable(1, rows);
        List<ExpenseRecord> expenses = extractor.extractFromTable(table);

        assertEquals(1, expenses.size());
        ExpenseRecord record = expenses.get(0);
        assertEquals(LocalDate.of(2026, 8, 2), record.date());
        assertEquals("Sunday", record.dayOfWeek());
        assertEquals("CITY MEAT SHOP", record.vendor());
        assertEquals(new BigDecimal("500.00"), record.amount());
    }

    @Test
    void testTranslateVendor() {
        assertEquals("CITY MEAT SHOP", extractor.translateVendor("UPI/DR/125723286955/CITY MEAT SHOP/UTIB/000000000001/PAYMENT FROM UPI"));
        assertEquals("JANE DOE", extractor.translateVendor("NEFT DR-SAMPN00000000001 -JANE DOE -SBIN0001001 -MONTHLY MAINTENANCE"));
        assertEquals("IMPS OUTWARD CHARGE", extractor.translateVendor("IMPS OUTWARD CHARGE"));
        // Multiple and trailing spaces cleanup
        assertEquals("FARM FRESH PRODUCE", extractor.translateVendor("UPI/DR/123/FARM  FRESH  PRODUCE /UTIB/123/PAY"));
        assertEquals("CITY POWER UTILITY", extractor.translateVendor("UPI/DR/456/ CITY POWER   UTILITY  /YESB/456/PAY"));
    }

    @Test
    void testExtractFromTableWithLeadingBlankRows() {
        List<List<String>> rows = List.of(
                List.of("", "", "", "", "", "", ""),
                List.of("Transaction Date", "Value Date", "Description/Narration", "Cheque/Reference No.", "Debit (INR)", "Credit (INR)", "Balance (INR)"),
                List.of("31 Oct 2026", "31 Oct 2026", "UPI/DR/097360279951/CORNER CAFE/YESB/000000000002/Payment from UPI", "097360279951", "100.00", "", "2,09,134.88")
        );

        ExtractedTable table = new ExtractedTable(1, rows);
        List<ExpenseRecord> expenses = extractor.extractFromTable(table);

        assertEquals(1, expenses.size());
        assertEquals("CORNER CAFE", expenses.get(0).vendor());
        assertEquals(new BigDecimal("100.00"), expenses.get(0).amount());
    }
}
