package com.abc.bsp.pipeline;

import com.abc.bsp.model.CategorizedExpenseRecord;
import de.vandermeer.asciitable.AsciiTable;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.BufferedWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Service to write classified expenses to a CSV file and display formatted ASCII summaries.
 */
@Component
public class ExpenseWriter {

    private static final Logger log = LoggerFactory.getLogger(ExpenseWriter.class);

    private final String defaultOutputPath;

    public ExpenseWriter(
            @Value("${pipeline.output-csv-path:classified_expenses.csv}") String defaultOutputPath) {
        this.defaultOutputPath = defaultOutputPath;
    }

    /**
     * Writes categorized expenses to the default configured CSV path.
     */
    public void write(List<CategorizedExpenseRecord> records) {
        write(records, defaultOutputPath);
    }

    /**
     * Writes categorized expenses to the specified output file path.
     */
    public void write(List<CategorizedExpenseRecord> records, String outputPath) {
        if (records == null || records.isEmpty()) {
            log.warn("No categorized records to write.");
            return;
        }

        try {
            Path path = Path.of(outputPath);
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }

            try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8);
                 CSVPrinter csvPrinter = new CSVPrinter(writer, CSVFormat.DEFAULT)) {

                csvPrinter.printRecord("Date", "Day of Week", "Description", "Vendor", "Category", "Debit Amount (INR)");

                for (CategorizedExpenseRecord record : records) {
                    csvPrinter.printRecord(
                            record.date() != null ? record.date().toString() : "",
                            record.dayOfWeek() != null ? record.dayOfWeek() : "",
                            record.rawDescription() != null ? record.rawDescription() : "",
                            record.vendor() != null ? record.vendor() : "",
                            record.category() != null ? record.category() : "",
                            record.amount() != null ? record.amount().toPlainString() : "0.00"
                    );
                }
                csvPrinter.flush();
            }

            System.out.println("Successfully exported " + records.size() + " classified expenses to: " + Path.of(outputPath).toAbsolutePath());
            log.info("Successfully exported {} classified expenses to: {}", records.size(), outputPath);

            // Print summary to console
            printCategorySummary(records);

        } catch (IOException e) {
            log.error("Failed to write classified expenses to CSV [{}]: {}", outputPath, e.getMessage(), e);
        }
    }

    /**
     * Prints an ASCII summary table showing total spending per category.
     */
    public void printCategorySummary(List<CategorizedExpenseRecord> records) {
        Map<String, BigDecimal> categoryTotals = new TreeMap<>();
        Map<String, Integer> categoryCounts = new TreeMap<>();
        BigDecimal grandTotal = BigDecimal.ZERO;

        for (CategorizedExpenseRecord record : records) {
            String category = record.category() != null ? record.category() : "Other";
            BigDecimal amount = record.amount() != null ? record.amount() : BigDecimal.ZERO;

            categoryTotals.merge(category, amount, BigDecimal::add);
            categoryCounts.merge(category, 1, Integer::sum);
            grandTotal = grandTotal.add(amount);
        }

        AsciiTable table = new AsciiTable();
        table.addRule();
        table.addRow("Expense Category", "Count", "Total Amount (INR)", "% of Total");
        table.addRule();

        for (Map.Entry<String, BigDecimal> entry : categoryTotals.entrySet()) {
            String category = entry.getKey();
            int count = categoryCounts.get(category);
            BigDecimal total = entry.getValue();
            BigDecimal percentage = grandTotal.compareTo(BigDecimal.ZERO) > 0
                    ? total.multiply(new BigDecimal("100")).divide(grandTotal, 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;

            table.addRow(category, count, String.format("%,.2f", total), percentage + "%");
            table.addRule();
        }

        table.addRow("GRAND TOTAL", records.size(), String.format("%,.2f", grandTotal), "100.00%");
        table.addRule();

        System.out.println("\n=== Classified Expense Summary by Category ===");
        System.out.println(table.render());
        System.out.println();
    }
}
