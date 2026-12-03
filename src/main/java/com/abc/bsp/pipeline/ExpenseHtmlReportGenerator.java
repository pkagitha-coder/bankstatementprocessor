package com.abc.bsp.pipeline;

import com.abc.bsp.model.CategorizedExpenseRecord;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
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
import java.time.LocalDate;
import java.util.*;

/**
 * Generates an interactive HTML & JavaScript report displaying category aggregations,
 * KPI summary metrics, and visual charts powered by Chart.js.
 */
@Component
public class ExpenseHtmlReportGenerator {

    private static final Logger log = LoggerFactory.getLogger(ExpenseHtmlReportGenerator.class);
    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(LocalDate.class, (com.google.gson.JsonSerializer<LocalDate>) (date, type, ctx) ->
                    new com.google.gson.JsonPrimitive(date != null ? date.toString() : ""))
            .setPrettyPrinting()
            .create();

    private final String defaultReportPath;

    public ExpenseHtmlReportGenerator(
            @Value("${pipeline.html-report-path:expense_report.html}") String defaultReportPath) {
        this.defaultReportPath = defaultReportPath;
    }

    /**
     * Generates the HTML report using the default configured file path.
     */
    public void generateReport(List<CategorizedExpenseRecord> records) {
        generateReport(records, defaultReportPath);
    }

    /**
     * Generates the HTML report and writes it to the specified output file path.
     */
    public void generateReport(List<CategorizedExpenseRecord> records, String outputPath) {
        if (records == null || records.isEmpty()) {
            log.warn("No categorized records to generate HTML report.");
            return;
        }

        try {
            ReportData reportData = computeReportData(records);
            String htmlContent = buildHtmlDocument(reportData);

            Path path = Path.of(outputPath);
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }

            try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                writer.write(htmlContent);
            }

            System.out.println("Successfully generated HTML Analytics Report: " + path.toAbsolutePath());
            log.info("Successfully generated HTML report at: {}", outputPath);

        } catch (IOException e) {
            log.error("Failed to write HTML report to [{}]: {}", outputPath, e.getMessage(), e);
        }
    }

    /**
     * Aggregates metrics and prepares structured data for the report.
     */
    public ReportData computeReportData(List<CategorizedExpenseRecord> records) {
        BigDecimal grandTotal = BigDecimal.ZERO;
        Map<String, BigDecimal> categoryTotals = new TreeMap<>();
        Map<String, Integer> categoryCounts = new TreeMap<>();
        Map<String, BigDecimal> dailyTotals = new TreeMap<>();

        LocalDate minDate = null;
        LocalDate maxDate = null;

        for (CategorizedExpenseRecord record : records) {
            BigDecimal amt = record.amount() != null ? record.amount() : BigDecimal.ZERO;
            grandTotal = grandTotal.add(amt);

            String cat = (record.category() != null && !record.category().isBlank()) ? record.category() : "Other";
            categoryTotals.merge(cat, amt, BigDecimal::add);
            categoryCounts.merge(cat, 1, Integer::sum);

            if (record.date() != null) {
                String dateStr = record.date().toString();
                dailyTotals.merge(dateStr, amt, BigDecimal::add);

                if (minDate == null || record.date().isBefore(minDate)) {
                    minDate = record.date();
                }
                if (maxDate == null || record.date().isAfter(maxDate)) {
                    maxDate = record.date();
                }
            }
        }

        List<CategorySummary> categorySummaries = new ArrayList<>();
        String topCategory = "-";
        BigDecimal topCategoryAmount = BigDecimal.ZERO;

        for (Map.Entry<String, BigDecimal> entry : categoryTotals.entrySet()) {
            String cat = entry.getKey();
            BigDecimal total = entry.getValue();
            int count = categoryCounts.get(cat);
            BigDecimal percentage = grandTotal.compareTo(BigDecimal.ZERO) > 0
                    ? total.multiply(new BigDecimal("100")).divide(grandTotal, 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            BigDecimal avg = count > 0 ? total.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP) : BigDecimal.ZERO;

            categorySummaries.add(new CategorySummary(cat, count, total.doubleValue(), avg.doubleValue(), percentage.doubleValue()));

            if (total.compareTo(topCategoryAmount) > 0) {
                topCategoryAmount = total;
                topCategory = cat;
            }
        }

        // Sort categories by total spend descending
        categorySummaries.sort((a, b) -> Double.compare(b.totalAmount(), a.totalAmount()));

        // Include zero-expense days for all calendar dates in the statement period
        if (minDate != null && maxDate != null) {
            LocalDate curr = minDate;
            while (!curr.isAfter(maxDate)) {
                dailyTotals.putIfAbsent(curr.toString(), BigDecimal.ZERO);
                curr = curr.plusDays(1);
            }
        }

        long daysCount = (minDate != null && maxDate != null)
                ? java.time.temporal.ChronoUnit.DAYS.between(minDate, maxDate) + 1
                : 1;
        BigDecimal dailyAvg = daysCount > 0
                ? grandTotal.divide(BigDecimal.valueOf(daysCount), 2, RoundingMode.HALF_UP)
                : grandTotal;

        String dateRange = (minDate != null && maxDate != null)
                ? minDate + " to " + maxDate
                : "N/A";

        return new ReportData(
                grandTotal.doubleValue(),
                records.size(),
                topCategory,
                topCategoryAmount.doubleValue(),
                dailyAvg.doubleValue(),
                dateRange,
                categorySummaries,
                dailyTotals,
                records
        );
    }

    /**
     * Builds the complete HTML/CSS/JavaScript document string.
     */
    private String buildHtmlDocument(ReportData data) {
        String jsonData = GSON.toJson(data);

        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <title>Bank Statement Expense Analytics Report</title>
                    <script src="https://cdn.jsdelivr.net/npm/chart.js"></script>
                    <style>
                        :root {
                            --primary: #2563eb;
                            --primary-dark: #1d4ed8;
                            --bg: #f8fafc;
                            --card-bg: #ffffff;
                            --text: #0f172a;
                            --text-muted: #64748b;
                            --border: #e2e8f0;
                            --success: #10b981;
                            --warning: #f59e0b;
                            --danger: #ef4444;
                            --radius: 12px;
                        }
                        * { box-sizing: border-box; margin: 0; padding: 0; }
                        body {
                            font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
                            background-color: var(--bg);
                            color: var(--text);
                            line-height: 1.5;
                            padding: 24px;
                        }
                        .container { max-width: 1300px; margin: 0 auto; }
                        header {
                            display: flex;
                            justify-content: space-between;
                            align-items: center;
                            margin-bottom: 24px;
                            padding-bottom: 16px;
                            border-bottom: 1px solid var(--border);
                        }
                        .title h1 { font-size: 1.8rem; font-weight: 700; color: #1e293b; }
                        .title p { color: var(--text-muted); font-size: 0.95rem; }
                        .badge-period {
                            background: #e0e7ff;
                            color: #3730a3;
                            padding: 6px 14px;
                            border-radius: 20px;
                            font-weight: 600;
                            font-size: 0.85rem;
                        }
                        .kpi-grid {
                            display: grid;
                            grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
                            gap: 16px;
                            margin-bottom: 24px;
                        }
                        .kpi-card {
                            background: var(--card-bg);
                            border: 1px solid var(--border);
                            border-radius: var(--radius);
                            padding: 20px;
                            box-shadow: 0 1px 3px rgba(0,0,0,0.05);
                        }
                        .kpi-card .label { font-size: 0.85rem; color: var(--text-muted); font-weight: 500; text-transform: uppercase; letter-spacing: 0.05em; }
                        .kpi-card .value { font-size: 1.6rem; font-weight: 700; margin-top: 6px; color: #0f172a; }
                        .kpi-card .subtext { font-size: 0.8rem; color: var(--text-muted); margin-top: 4px; }
                        .charts-grid {
                            display: grid;
                            grid-template-columns: 1fr 1fr;
                            gap: 20px;
                            margin-bottom: 24px;
                        }
                        .chart-full { grid-column: span 2; }
                        @media (max-width: 900px) {
                            .charts-grid { grid-template-columns: 1fr; }
                            .chart-full { grid-column: span 1; }
                        }
                        .card {
                            background: var(--card-bg);
                            border: 1px solid var(--border);
                            border-radius: var(--radius);
                            padding: 20px;
                            box-shadow: 0 1px 3px rgba(0,0,0,0.05);
                        }
                        .card-title {
                            font-size: 1.1rem;
                            font-weight: 600;
                            color: #1e293b;
                            margin-bottom: 16px;
                            display: flex;
                            justify-content: space-between;
                            align-items: center;
                        }
                        .chart-container { position: relative; height: 320px; }
                        table {
                            width: 100%;
                            border-collapse: collapse;
                            font-size: 0.9rem;
                        }
                        th, td {
                            padding: 12px 14px;
                            text-align: left;
                            border-bottom: 1px solid var(--border);
                        }
                        th {
                            background: #f1f5f9;
                            color: #475569;
                            font-weight: 600;
                            position: sticky;
                            top: 0;
                        }
                        tbody tr:hover { background-color: #f8fafc; }
                        .cat-badge {
                            display: inline-block;
                            padding: 3px 10px;
                            border-radius: 12px;
                            font-size: 0.75rem;
                            font-weight: 600;
                            background: #e2e8f0;
                            color: #334155;
                        }
                        .progress-bar-bg {
                            background: #e2e8f0;
                            border-radius: 6px;
                            height: 8px;
                            width: 100px;
                            overflow: hidden;
                            display: inline-block;
                            vertical-align: middle;
                            margin-right: 8px;
                        }
                        .progress-bar-fill {
                            background: var(--primary);
                            height: 100%;
                            border-radius: 6px;
                        }
                        .filter-bar {
                            display: flex;
                            gap: 12px;
                            margin-bottom: 16px;
                            flex-wrap: wrap;
                        }
                        .search-input, .select-filter {
                            padding: 8px 14px;
                            border: 1px solid var(--border);
                            border-radius: 8px;
                            font-size: 0.9rem;
                            outline: none;
                        }
                        .search-input { flex: 1; min-width: 250px; }
                        .search-input:focus, .select-filter:focus { border-color: var(--primary); }
                        .table-container { max-height: 480px; overflow-y: auto; border: 1px solid var(--border); border-radius: 8px; }
                        .text-right { text-align: right; }
                        footer { margin-top: 32px; text-align: center; color: var(--text-muted); font-size: 0.85rem; }
                    </style>
                </head>
                <body>
                    <div class="container">
                        <header>
                            <div class="title">
                                <h1>Expense Analytics Dashboard</h1>
                                <p>Automated pipeline classification and spending insights</p>
                            </div>
                            <div class="badge-period" id="statementPeriod">Period: Loading...</div>
                        </header>

                        <!-- KPI Summary Cards -->
                        <div class="kpi-grid">
                            <div class="kpi-card">
                                <div class="label">Total Expenditure</div>
                                <div class="value" id="kpiTotalSpend">₹0.00</div>
                                <div class="subtext">Net debit expenses</div>
                            </div>
                            <div class="kpi-card">
                                <div class="label">Total Transactions</div>
                                <div class="value" id="kpiTotalCount">0</div>
                                <div class="subtext">Processed expense items</div>
                            </div>
                            <div class="kpi-card">
                                <div class="label">Top Category</div>
                                <div class="value" id="kpiTopCategory">-</div>
                                <div class="subtext" id="kpiTopCategorySub">₹0.00</div>
                            </div>
                            <div class="kpi-card">
                                <div class="label">Average Daily Spend</div>
                                <div class="value" id="kpiDailyAvg">₹0.00</div>
                                <div class="subtext">Across statement active days</div>
                            </div>
                        </div>

                        <!-- Charts Section -->
                        <div class="charts-grid">
                            <div class="card">
                                <div class="card-title">Spending by Category (INR)</div>
                                <div class="chart-container">
                                    <canvas id="barChart"></canvas>
                                </div>
                            </div>
                            <div class="card">
                                <div class="card-title">Expense Share Distribution</div>
                                <div class="chart-container">
                                    <canvas id="doughnutChart"></canvas>
                                </div>
                            </div>
                            <div class="card chart-full">
                                <div class="card-title">Daily Spending Over Time</div>
                                <div class="chart-container">
                                    <canvas id="dailyBarChart"></canvas>
                                </div>
                            </div>
                        </div>

                        <!-- Category Breakdown Table -->
                        <div class="card" style="margin-bottom: 24px;">
                            <div class="card-title">Category Aggregations & Performance</div>
                            <table id="categorySummaryTable">
                                <thead>
                                    <tr>
                                        <th>Category</th>
                                        <th class="text-right">Transaction Count</th>
                                        <th class="text-right">Total Amount (INR)</th>
                                        <th class="text-right">Average / Txn (INR)</th>
                                        <th class="text-right">Spending Share</th>
                                    </tr>
                                </thead>
                                <tbody></tbody>
                            </table>
                        </div>

                        <!-- Interactive Transaction Explorer -->
                        <div class="card">
                            <div class="card-title">
                                <span>Transaction Explorer</span>
                                <span style="font-size: 0.85rem; font-weight: normal; color: var(--text-muted);" id="txCounter">Showing 0 transactions</span>
                            </div>
                            <div class="filter-bar">
                                <input type="text" id="txSearchInput" class="search-input" placeholder="Search by vendor, description, or date...">
                                <select id="categoryFilter" class="select-filter">
                                    <option value="ALL">All Categories</option>
                                </select>
                            </div>
                            <div class="table-container">
                                <table id="transactionsTable">
                                    <thead>
                                        <tr>
                                            <th>Date</th>
                                            <th>Day</th>
                                            <th>Vendor</th>
                                            <th>Category</th>
                                            <th>Description</th>
                                            <th class="text-right">Amount (INR)</th>
                                        </tr>
                                    </thead>
                                    <tbody></tbody>
                                </table>
                            </div>
                        </div>

                        <footer>
                            Generated by Spring Cloud Function Bank Statement Processor Pipeline
                        </footer>
                    </div>

                    <script>
                        const data = {{JSON_DATA}};

                        // Palette colors for charts
                        const colors = [
                            '#3b82f6', '#10b981', '#f59e0b', '#ef4444', '#8b5cf6',
                            '#ec4899', '#06b6d4', '#84cc16', '#64748b', '#f97316',
                            '#14b8a6', '#6366f1'
                        ];

                        // Initialize KPIs
                        document.getElementById('statementPeriod').innerText = "Period: " + data.dateRange;
                        document.getElementById('kpiTotalSpend').innerText = "₹" + data.grandTotal.toLocaleString('en-IN', {minimumFractionDigits: 2});
                        document.getElementById('kpiTotalCount').innerText = data.totalTransactions;
                        document.getElementById('kpiTopCategory').innerText = data.topCategory;
                        document.getElementById('kpiTopCategorySub').innerText = "₹" + data.topCategoryAmount.toLocaleString('en-IN', {minimumFractionDigits: 2});
                        document.getElementById('kpiDailyAvg').innerText = "₹" + data.dailyAverage.toLocaleString('en-IN', {minimumFractionDigits: 2});

                        // Populate Category Summary Table
                        const catTbody = document.querySelector('#categorySummaryTable tbody');
                        const catFilter = document.getElementById('categoryFilter');

                        data.categorySummaries.forEach((cat, idx) => {
                            const tr = document.createElement('tr');
                            tr.innerHTML = `
                                <td><span class="cat-badge" style="background: ${colors[idx % colors.length]}20; color: ${colors[idx % colors.length]}; border: 1px solid ${colors[idx % colors.length]}50;">${cat.category}</span></td>
                                <td class="text-right">${cat.count}</td>
                                <td class="text-right" style="font-weight: 600;">₹${cat.totalAmount.toLocaleString('en-IN', {minimumFractionDigits: 2})}</td>
                                <td class="text-right">₹${cat.averageAmount.toLocaleString('en-IN', {minimumFractionDigits: 2})}</td>
                                <td class="text-right">
                                    <div class="progress-bar-bg">
                                        <div class="progress-bar-fill" style="width: ${cat.percentage}%; background: ${colors[idx % colors.length]}"></div>
                                    </div>
                                    <span>${cat.percentage.toFixed(2)}%</span>
                                </td>
                            `;
                            catTbody.appendChild(tr);

                            // Add to dropdown
                            const opt = document.createElement('option');
                            opt.value = cat.category;
                            opt.innerText = cat.category;
                            catFilter.appendChild(opt);
                        });

                        // Render Bar Chart
                        const catLabels = data.categorySummaries.map(c => c.category);
                        const catValues = data.categorySummaries.map(c => c.totalAmount);

                        new Chart(document.getElementById('barChart'), {
                            type: 'bar',
                            data: {
                                labels: catLabels,
                                datasets: [{
                                    label: 'Amount (INR)',
                                    data: catValues,
                                    backgroundColor: colors.slice(0, catLabels.length),
                                    borderRadius: 6
                                }]
                            },
                            options: {
                                responsive: true,
                                maintainAspectRatio: false,
                                plugins: { legend: { display: false } },
                                scales: {
                                    y: {
                                        beginAtZero: true,
                                        ticks: { callback: v => '₹' + v.toLocaleString('en-IN') }
                                    }
                                }
                            }
                        });

                        // Render Doughnut Chart
                        new Chart(document.getElementById('doughnutChart'), {
                            type: 'doughnut',
                            data: {
                                labels: catLabels,
                                datasets: [{
                                    data: catValues,
                                    backgroundColor: colors.slice(0, catLabels.length),
                                    borderWidth: 2
                                }]
                            },
                            options: {
                                responsive: true,
                                maintainAspectRatio: false,
                                plugins: {
                                    legend: { position: 'right' },
                                    tooltip: {
                                        callbacks: {
                                            label: ctx => ` ${ctx.label}: ₹${ctx.raw.toLocaleString('en-IN', {minimumFractionDigits: 2})} (${((ctx.raw/data.grandTotal)*100).toFixed(1)}%)`
                                        }
                                    }
                                }
                            }
                        });

                        // Render Daily Bar Chart
                        const dailyDates = Object.keys(data.dailyTotals);
                        const dailyValues = Object.values(data.dailyTotals);

                        new Chart(document.getElementById('dailyBarChart'), {
                            type: 'bar',
                            data: {
                                labels: dailyDates,
                                datasets: [{
                                    label: 'Daily Spend (INR)',
                                    data: dailyValues,
                                    backgroundColor: '#2563eb',
                                    borderRadius: 4
                                }]
                            },
                            options: {
                                responsive: true,
                                maintainAspectRatio: false,
                                interaction: {
                                    mode: 'index',
                                    intersect: false
                                },
                                plugins: {
                                    legend: { display: false },
                                    tooltip: {
                                        callbacks: {
                                            label: ctx => ` Spend: ₹${ctx.raw.toLocaleString('en-IN', {minimumFractionDigits: 2})}`
                                        }
                                    }
                                },
                                scales: {
                                    y: {
                                        beginAtZero: true,
                                        ticks: { callback: v => '₹' + v.toLocaleString('en-IN') }
                                    }
                                }
                            }
                        });

                        // Populate and Filter Transactions Table
                        const txTbody = document.querySelector('#transactionsTable tbody');
                        const searchInput = document.getElementById('txSearchInput');
                        const txCounter = document.getElementById('txCounter');

                        function renderTransactions() {
                            const query = searchInput.value.toLowerCase().trim();
                            const selectedCat = catFilter.value;
                            txTbody.innerHTML = '';

                            const filtered = data.transactions.filter(tx => {
                                const matchesCat = selectedCat === 'ALL' || tx.category === selectedCat;
                                const desc = (tx.rawDescription || '').toLowerCase();
                                const vendor = (tx.vendor || '').toLowerCase();
                                const date = (tx.date || '').toLowerCase();
                                const matchesQuery = !query || desc.includes(query) || vendor.includes(query) || date.includes(query);
                                return matchesCat && matchesQuery;
                            });

                            txCounter.innerText = `Showing ${filtered.length} of ${data.transactions.length} transactions`;

                            filtered.forEach(tx => {
                                const tr = document.createElement('tr');
                                tr.innerHTML = `
                                    <td>${tx.date || ''}</td>
                                    <td>${tx.dayOfWeek || ''}</td>
                                    <td style="font-weight: 600;">${tx.vendor || ''}</td>
                                    <td><span class="cat-badge">${tx.category || 'Other'}</span></td>
                                    <td style="color: var(--text-muted); font-size: 0.8rem;">${tx.rawDescription || ''}</td>
                                    <td class="text-right" style="font-weight: 600;">₹${(tx.amount || 0).toLocaleString('en-IN', {minimumFractionDigits: 2})}</td>
                                `;
                                txTbody.appendChild(tr);
                            });
                        }

                        searchInput.addEventListener('input', renderTransactions);
                        catFilter.addEventListener('change', renderTransactions);
                        renderTransactions();
                    </script>
                </body>
                </html>
                """.replace("{{JSON_DATA}}", jsonData);
    }

    // Helper Record Classes for JSON serialization
    public record ReportData(
            double grandTotal,
            int totalTransactions,
            String topCategory,
            double topCategoryAmount,
            double dailyAverage,
            String dateRange,
            List<CategorySummary> categorySummaries,
            Map<String, BigDecimal> dailyTotals,
            List<CategorizedExpenseRecord> transactions
    ) {}

    public record CategorySummary(
            String category,
            int count,
            double totalAmount,
            double averageAmount,
            double percentage
    ) {}
}
