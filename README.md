# Bank Statement Processor

A Spring Boot and Spring Cloud Function data pipeline for extracting debit transactions from bank statement CSV files, classifying expenses against an external YAML vendor mapping, exporting categorized CSV data, and generating an interactive HTML analytics dashboard.

## Features

- **Dynamic Statement Extraction (`ExpenseExtractor` / `CsvTableExtractor`)**: Auto-detects the transaction table header row regardless of leading account metadata rows, filters out credits, non-debit entries, and summary/footer rows, and normalizes merchant names from UPI, NEFT, IMPS, and UPI Lite descriptions.
- **Configurable Vendor Classification (`VendorCategoryMappingService`)**: Loads categories and matching rules from an external YAML file (`vendor-categories.yml`), matching by exact vendor name, vendor substring, or raw description substring with fallback to a configurable default category (`Other`).
- **Spring Cloud Function Pipeline (`ExpensePipelineFunctions` / `PipelineRunner`)**: Composes `extractExpenses`, `classifyExpenses`, `writeExpenses`, and `generateHtmlReport` as Spring beans.
- **CSV Export & Console Summary (`ExpenseWriter`)**: Writes classified transactions to `classified_expenses.csv` and prints an ASCII summary table grouped by category.
- **Interactive HTML Analytics Report (`ExpenseHtmlReportGenerator`)**: Generates a standalone `expense_report.html` dashboard using Chart.js with KPI cards, category bar/doughnut charts, daily spend timeline, category breakdown table, and searchable/filterable transaction explorer.

## Tech Stack

- **Java 25**
- **Spring Boot 4.1.1**
- **Spring Cloud Function 5.0.5**
- **Apache Commons CSV** (CSV parsing and export)
- **SnakeYAML** (YAML vendor category configuration)
- **AsciiTable** (console summary formatting)
- **Gson & Chart.js** (HTML report data serialization and visualization)
- **Apache Tabula** (`TabulaPdfExtractor` utility for PDF table extraction)

## Project Structure

```text
src/
├── main/
│   ├── java/com/abc/bsp/
│   │   ├── extractor/   # CSV and PDF table extractors
│   │   ├── model/       # ExpenseRecord, CategorizedExpenseRecord, ExtractedTable, VendorCategoryConfig
│   │   ├── pipeline/    # ExpenseExtractor, ExpensePipelineFunctions, ExpenseWriter, ExpenseHtmlReportGenerator, PipelineRunner
│   │   └── service/     # VendorCategoryMappingService
│   └── resources/
│       ├── application.properties
│       ├── stmt.csv                 # Generic sample bank statement CSV
│       └── vendor-categories.yml    # Generic vendor-to-category mapping rules
└── test/
    └── java/com/abc/bsp/...         # Unit and Spring context tests
```

## Quick Start

### 1. Run Tests

```bash
./mvnw clean test
```

### 2. Run the Pipeline with Sample Data

The project includes a generic sample statement (`src/main/resources/stmt.csv`) and generic vendor mapping (`src/main/resources/vendor-categories.yml`):

```bash
./mvnw spring-boot:run
```

This will:
1. Extract debit expenses from `classpath:stmt.csv`
2. Classify each transaction using `classpath:vendor-categories.yml`
3. Print an ASCII category summary to the console
4. Generate `classified_expenses.csv` and `expense_report.html` in the project root (both are gitignored)

Open `expense_report.html` in any web browser to view the interactive dashboard.

## Using Your Own Statement & Vendor Mappings

To process your own bank statements without modifying tracked repository files:

1. **Keep personal files ignored by Git**:
   - Bank statements matching `*_stmt.csv` / `*_stmt.pdf` (e.g., `dec_stmt.csv`) are already ignored in `.gitignore`.
   - Personal vendor configs named `vendor-categories-local.yml` or `*-vendor-categories.yml` are ignored in `.gitignore`.
   - Local Spring override files named `application-local.properties` are ignored in `.gitignore`.

2. **Option A: Pass paths via command-line arguments**:
   ```bash
   ./mvnw spring-boot:run -Dspring-boot.run.arguments="--statement.file-path=file:/path/to/my_stmt.csv --pipeline.vendor-mapping-path=file:/path/to/vendor-categories-local.yml"
   ```

3. **Option B: Use a gitignored `application-local.properties`**:
   Create `src/main/resources/application-local.properties`:
   ```properties
   statement.file-path=classpath:my_stmt.csv
   pipeline.vendor-mapping-path=classpath:vendor-categories-local.yml
   ```
   Then run with the `local` Spring profile:
   ```bash
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
   ```

## Configuration Reference

| Property | Default | Description |
| --- | --- | --- |
| `statement.file-path` | `classpath:stmt.csv` | Input bank statement CSV resource (`classpath:` or `file:`) |
| `statement.header-row` | `1` | 1-based start row to begin scanning for table headers |
| `statement.end-row` | *(unset / EOF)* | Optional inclusive 1-based end row limit |
| `pipeline.enabled` | `true` | Enables/disables automatic execution on startup |
| `pipeline.vendor-mapping-path` | `classpath:vendor-categories.yml` | Vendor category YAML resource |
| `pipeline.output-csv-path` | `classified_expenses.csv` | Output path for the classified CSV file |
| `pipeline.html-report-enabled` | `true` | Enables/disables HTML dashboard generation |
| `pipeline.html-report-path` | `expense_report.html` | Output path for the HTML analytics report |
