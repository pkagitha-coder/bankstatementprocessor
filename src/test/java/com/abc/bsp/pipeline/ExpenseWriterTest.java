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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExpenseWriterTest {

    private ExpenseWriter writer;

    @BeforeEach
    void setUp() {
        writer = new ExpenseWriter("classified_expenses.csv");
    }

    @Test
    void testWriteToCsv(@TempDir Path tempDir) throws IOException {
        Path csvFile = tempDir.resolve("test_classified.csv");
        List<CategorizedExpenseRecord> records = List.of(
                new CategorizedExpenseRecord(
                        LocalDate.of(2026, 8, 2),
                        "Sunday",
                        "UPI/DR/123/CITY MEAT SHOP/...",
                        "CITY MEAT SHOP",
                        "Meat & Seafood",
                        new BigDecimal("500.00")
                ),
                new CategorizedExpenseRecord(
                        LocalDate.of(2026, 8, 3),
                        "Monday",
                        "UPI/DR/456/FRESH GROCERY MART/...",
                        "FRESH GROCERY MART",
                        "Groceries",
                        new BigDecimal("58.50")
                )
        );

        writer.write(records, csvFile.toString());

        assertTrue(Files.exists(csvFile));
        List<String> lines = Files.readAllLines(csvFile);
        assertEquals(3, lines.size());
        assertEquals("Date,Day of Week,Description,Vendor,Category,Debit Amount (INR)", lines.get(0));
        assertEquals("2026-08-02,Sunday,UPI/DR/123/CITY MEAT SHOP/...,CITY MEAT SHOP,Meat & Seafood,500.00", lines.get(1));
        assertEquals("2026-08-03,Monday,UPI/DR/456/FRESH GROCERY MART/...,FRESH GROCERY MART,Groceries,58.50", lines.get(2));
    }
}
