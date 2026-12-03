package com.abc.bsp.pipeline;

import com.abc.bsp.model.CategorizedExpenseRecord;
import com.abc.bsp.model.ExpenseRecord;
import com.abc.bsp.service.VendorCategoryMappingService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Spring Cloud Function definitions for the Expense Data Pipeline.
 *
 * Pipeline Flow:
 *   extractExpenses (Supplier)
 *      -> classifyExpenses (Function)
 *      -> writeExpenses (Consumer)
 */
@Configuration
public class ExpensePipelineFunctions {

    /**
     * Pipeline Step 1 (Source / Extractor):
     * Extracts expense records from the CSV statement file.
     */
    @Bean
    public Supplier<List<ExpenseRecord>> extractExpenses(ExpenseExtractor extractor) {
        return extractor::extract;
    }

    /**
     * Pipeline Step 2 (Batch Transformer / Classifier):
     * Classifies a list of extracted expense records into categories
     * based on vendor mapping loaded from external config.
     */
    @Bean
    public Function<List<ExpenseRecord>, List<CategorizedExpenseRecord>> classifyExpenses(
            VendorCategoryMappingService mappingService) {
        return expenses -> expenses.stream()
                .map(expense -> {
                    String category = mappingService.classify(expense.vendor(), expense.rawDescription());
                    return new CategorizedExpenseRecord(
                            expense.date(),
                            expense.dayOfWeek(),
                            expense.rawDescription(),
                            expense.vendor(),
                            category,
                            expense.amount()
                    );
                })
                .toList();
    }

    /**
     * Item-level Transformer Function:
     * Classifies a single expense record into a categorized expense.
     */
    @Bean
    public Function<ExpenseRecord, CategorizedExpenseRecord> classifySingleExpense(
            VendorCategoryMappingService mappingService) {
        return expense -> {
            String category = mappingService.classify(expense.vendor(), expense.rawDescription());
            return new CategorizedExpenseRecord(
                    expense.date(),
                    expense.dayOfWeek(),
                    expense.rawDescription(),
                    expense.vendor(),
                    category,
                    expense.amount()
            );
        };
    }

    /**
     * Pipeline Step 3 (Sink / Writer):
     * Writes classified expense records to CSV and renders console summary.
     */
    @Bean
    public Consumer<List<CategorizedExpenseRecord>> writeExpenses(ExpenseWriter writer) {
        return writer::write;
    }

    /**
     * Pipeline Step 4 (Sink / Report Generator):
     * Generates interactive HTML JavaScript analytics dashboard report with charts.
     */
    @Bean
    public Consumer<List<CategorizedExpenseRecord>> generateHtmlReport(ExpenseHtmlReportGenerator reportGenerator) {
        return reportGenerator::generateReport;
    }
}
