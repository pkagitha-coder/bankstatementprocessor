package com.abc.bsp.pipeline;

import com.abc.bsp.model.CategorizedExpenseRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ExpenseHtmlReportGeneratorTest {

    private ExpenseHtmlReportGenerator reportGenerator;

    @BeforeEach
    void setUp() {
        reportGenerator = new ExpenseHtmlReportGenerator("expense_report.html");
    }

    @Test
    void testComputeReportData() {
        List<CategorizedExpenseRecord> records = List.of(
                new CategorizedExpenseRecord(
                        LocalDate.of(2026, 8, 2), "Sunday", "UPI/1/FRESH GROCERY MART", "FRESH GROCERY MART", "Groceries", new BigDecimal("100.00")
                ),
                new CategorizedExpenseRecord(
                        LocalDate.of(2026, 8, 2), "Sunday", "UPI/2/QUICK MART", "QUICK MART", "Groceries", new BigDecimal("200.00")
                ),
                new CategorizedExpenseRecord(
                        LocalDate.of(2026, 8, 3), "Monday", "UPI/3/MEAT", "CITY MEAT SHOP", "Meat & Seafood", new BigDecimal("500.00")
                )
        );

        ExpenseHtmlReportGenerator.ReportData data = reportGenerator.computeReportData(records);

        assertEquals(800.00, data.grandTotal(), 0.001);
        assertEquals(3, data.totalTransactions());
        assertEquals("Meat & Seafood", data.topCategory());
        assertEquals(500.00, data.topCategoryAmount(), 0.001);
        assertEquals("2026-08-02 to 2026-08-03", data.dateRange());

        // Categories sorted descending: Meat & Seafood (500), Groceries (300)
        assertEquals(2, data.categorySummaries().size());
        assertEquals("Meat & Seafood", data.categorySummaries().get(0).category());
        assertEquals(500.00, data.categorySummaries().get(0).totalAmount(), 0.001);
        assertEquals(62.5, data.categorySummaries().get(0).percentage(), 0.001);

        assertEquals("Groceries", data.categorySummaries().get(1).category());
        assertEquals(300.00, data.categorySummaries().get(1).totalAmount(), 0.001);
        assertEquals(37.5, data.categorySummaries().get(1).percentage(), 0.001);

        // Daily totals
        assertEquals(2, data.dailyTotals().size());
        assertEquals(new BigDecimal("300.00"), data.dailyTotals().get("2026-08-02"));
        assertEquals(new BigDecimal("500.00"), data.dailyTotals().get("2026-08-03"));
    }

    @Test
    void testComputeReportDataIncludesZeroExpenseDays() {
        List<CategorizedExpenseRecord> records = List.of(
                new CategorizedExpenseRecord(
                        LocalDate.of(2026, 8, 1), "Saturday", "UPI/1/STORE", "STORE", "Shopping", new BigDecimal("100.00")
                ),
                new CategorizedExpenseRecord(
                        LocalDate.of(2026, 8, 4), "Tuesday", "UPI/2/STORE", "STORE", "Shopping", new BigDecimal("200.00")
                )
        );

        ExpenseHtmlReportGenerator.ReportData data = reportGenerator.computeReportData(records);

        // Should include 2026-08-01, 2026-08-02, 2026-08-03, 2026-08-04
        assertEquals(4, data.dailyTotals().size());
        assertEquals(new BigDecimal("100.00"), data.dailyTotals().get("2026-08-01"));
        assertEquals(BigDecimal.ZERO, data.dailyTotals().get("2026-08-02"));
        assertEquals(BigDecimal.ZERO, data.dailyTotals().get("2026-08-03"));
        assertEquals(new BigDecimal("200.00"), data.dailyTotals().get("2026-08-04"));
    }

    @Test
    void testGenerateReport(@TempDir Path tempDir) throws IOException {
        Path reportFile = tempDir.resolve("test_report.html");
        List<CategorizedExpenseRecord> records = List.of(
                new CategorizedExpenseRecord(
                        LocalDate.of(2026, 8, 2), "Sunday", "UPI/1/FRESH GROCERY MART", "FRESH GROCERY MART", "Groceries", new BigDecimal("100.00")
                )
        );

        reportGenerator.generateReport(records, reportFile.toString());

        assertTrue(Files.exists(reportFile));
        String html = Files.readString(reportFile);

        assertTrue(html.contains("<!DOCTYPE html>"));
        assertTrue(html.contains("Expense Analytics Dashboard"));
        assertTrue(html.contains("chart.js"));
        assertTrue(html.contains("barChart"));
        assertTrue(html.contains("doughnutChart"));
        assertTrue(html.contains("dailyBarChart"));
        assertTrue(html.contains("FRESH GROCERY MART"));
        assertTrue(html.contains("Groceries"));
    }
}
