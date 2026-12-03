package com.abc.bsp.pipeline;

import com.abc.bsp.model.CategorizedExpenseRecord;
import com.abc.bsp.model.ExpenseRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Runner that executes the composed Spring Function pipeline on application startup.
 */
@Component
@Order(1)
public class PipelineRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PipelineRunner.class);

    private final boolean enabled;
    private final boolean htmlReportEnabled;
    private final Supplier<List<ExpenseRecord>> extractExpenses;
    private final Function<List<ExpenseRecord>, List<CategorizedExpenseRecord>> classifyExpenses;
    private final Consumer<List<CategorizedExpenseRecord>> writeExpenses;
    private final Consumer<List<CategorizedExpenseRecord>> generateHtmlReport;

    public PipelineRunner(
            @Value("${pipeline.enabled:true}") boolean enabled,
            @Value("${pipeline.html-report-enabled:true}") boolean htmlReportEnabled,
            Supplier<List<ExpenseRecord>> extractExpenses,
            Function<List<ExpenseRecord>, List<CategorizedExpenseRecord>> classifyExpenses,
            Consumer<List<CategorizedExpenseRecord>> writeExpenses,
            Consumer<List<CategorizedExpenseRecord>> generateHtmlReport) {
        this.enabled = enabled;
        this.htmlReportEnabled = htmlReportEnabled;
        this.extractExpenses = extractExpenses;
        this.classifyExpenses = classifyExpenses;
        this.writeExpenses = writeExpenses;
        this.generateHtmlReport = generateHtmlReport;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            log.info("Expense Data Pipeline is disabled (pipeline.enabled=false).");
            return;
        }

        System.out.println("===============================================================================");
        System.out.println(">>> Starting Spring Function Expense Data Pipeline <<<");
        System.out.println("===============================================================================");

        // Step 1: Extract expense info from CSV file
        List<ExpenseRecord> expenses = extractExpenses.get();
        System.out.println("Step 1 [Extract]: Extracted " + expenses.size() + " expense records from statement CSV.");

        // Step 2: Classify expense types based on external vendor mapping config
        List<CategorizedExpenseRecord> categorized = classifyExpenses.apply(expenses);
        System.out.println("Step 2 [Classify]: Successfully classified " + categorized.size() + " expense records.");

        // Step 3: Write classified expenses to CSV file and print console summary
        writeExpenses.accept(categorized);
        System.out.println("Step 3 [Write CSV]: Export to CSV and console summary completed.");

        // Step 4: Generate interactive HTML & JavaScript report with charts and aggregations
        if (htmlReportEnabled) {
            generateHtmlReport.accept(categorized);
            System.out.println("Step 4 [HTML Analytics Report]: Dashboard generated successfully.");
        }

        System.out.println("===============================================================================");
        System.out.println(">>> Spring Function Expense Data Pipeline Completed Successfully <<<");
        System.out.println("===============================================================================\n");
    }
}
