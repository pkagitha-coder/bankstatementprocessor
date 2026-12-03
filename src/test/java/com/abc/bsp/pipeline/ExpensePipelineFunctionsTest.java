package com.abc.bsp.pipeline;

import com.abc.bsp.model.CategorizedExpenseRecord;
import com.abc.bsp.model.ExpenseRecord;
import com.abc.bsp.service.VendorCategoryMappingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.DefaultResourceLoader;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExpensePipelineFunctionsTest {

    private ExpensePipelineFunctions functions;
    private VendorCategoryMappingService mappingService;
    private ExpenseExtractor extractor;

    @BeforeEach
    void setUp() {
        functions = new ExpensePipelineFunctions();
        mappingService = new VendorCategoryMappingService(new DefaultResourceLoader(), "classpath:vendor-categories.yml");
        mappingService.init();
    }

    @Test
    void testPipelineStepExecutionAndComposition(@TempDir Path tempDir) throws IOException {
        Path outputCsv = tempDir.resolve("out.csv");
        ExpenseWriter tempWriter = new ExpenseWriter(outputCsv.toString());

        List<ExpenseRecord> sampleExtracted = List.of(
                new ExpenseRecord(LocalDate.of(2026, 8, 2), "Sunday", "UPI/DR/1/CITY MEAT SHOP/STATICQR", "CITY MEAT SHOP", new BigDecimal("500.00")),
                new ExpenseRecord(LocalDate.of(2026, 8, 3), "Monday", "UPI/DR/2/QUICK MART/PHONEPE", "QUICK MART EXPRESS", new BigDecimal("312.00")),
                new ExpenseRecord(LocalDate.of(2026, 8, 4), "Tuesday", "UPI/DR/3/UNKNOWN/PAY", "UNKNOWN VENDOR", new BigDecimal("99.00"))
        );

        extractor = new ExpenseExtractor(null, null, 0, null) {
            @Override
            public List<ExpenseRecord> extract() {
                return sampleExtracted;
            }
        };

        // Step 1: Supplier
        Supplier<List<ExpenseRecord>> extractSupplier = functions.extractExpenses(extractor);
        List<ExpenseRecord> extracted = extractSupplier.get();
        assertEquals(3, extracted.size());

        // Step 2: Function
        Function<List<ExpenseRecord>, List<CategorizedExpenseRecord>> classifier = functions.classifyExpenses(mappingService);
        List<CategorizedExpenseRecord> categorized = classifier.apply(extracted);
        assertEquals(3, categorized.size());

        assertEquals("Meat & Seafood", categorized.get(0).category());
        assertEquals("Groceries", categorized.get(1).category());
        assertEquals("Other", categorized.get(2).category());

        // Step 3: Consumer
        Consumer<List<CategorizedExpenseRecord>> sink = functions.writeExpenses(tempWriter);
        sink.accept(categorized);

        assertTrue(Files.exists(outputCsv));
        List<String> lines = Files.readAllLines(outputCsv);
        assertEquals(4, lines.size()); // Header + 3 records
        assertEquals("Date,Day of Week,Description,Vendor,Category,Debit Amount (INR)", lines.get(0));
        assertTrue(lines.get(1).contains("CITY MEAT SHOP,Meat & Seafood,500.00"));
        assertTrue(lines.get(2).contains("Groceries,312.00"));
        assertTrue(lines.get(3).contains("Other,99.00"));
    }

    @Test
    void testClassifySingleExpense() {
        Function<ExpenseRecord, CategorizedExpenseRecord> singleClassifier = functions.classifySingleExpense(mappingService);
        ExpenseRecord record = new ExpenseRecord(
                LocalDate.of(2026, 8, 2),
                "Sunday",
                "UPI/DR/1/FRESH GROCERY MART",
                "FRESH GROCERY MART",
                new BigDecimal("58.50")
        );

        CategorizedExpenseRecord categorized = singleClassifier.apply(record);
        assertEquals("Groceries", categorized.category());
        assertEquals(new BigDecimal("58.50"), categorized.amount());
    }

    @Test
    void testGenerateHtmlReportBean(@TempDir Path tempDir) throws IOException {
        Path reportFile = tempDir.resolve("out.html");
        ExpenseHtmlReportGenerator reportGenerator = new ExpenseHtmlReportGenerator(reportFile.toString());

        Consumer<List<CategorizedExpenseRecord>> reportConsumer = functions.generateHtmlReport(reportGenerator);

        List<CategorizedExpenseRecord> sample = List.of(
                new CategorizedExpenseRecord(
                        LocalDate.of(2026, 8, 2), "Sunday", "UPI/1/FRESH GROCERY MART", "FRESH GROCERY MART", "Groceries", new BigDecimal("100.00")
                )
        );

        reportConsumer.accept(sample);

        assertTrue(Files.exists(reportFile));
        assertTrue(Files.readString(reportFile).contains("Expense Analytics Dashboard"));
    }
}
