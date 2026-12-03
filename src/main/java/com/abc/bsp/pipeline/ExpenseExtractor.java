package com.abc.bsp.pipeline;

import com.abc.bsp.extractor.CsvTableExtractor;
import com.abc.bsp.model.ExpenseRecord;
import com.abc.bsp.model.ExtractedTable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.TextStyle;
import java.util.*;

/**
 * Service to extract expense records from bank statement CSV files.
 */
@Component
public class ExpenseExtractor {

    private static final Logger log = LoggerFactory.getLogger(ExpenseExtractor.class);

    private static final DateTimeFormatter DATE_FORMATTER = new DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("[dd MMM yyyy][d MMM yyyy][dd-MMM-yyyy][d-MMM-yyyy][yyyy-MM-dd][dd/MM/yyyy][dd-MM-yyyy][d/M/yyyy]")
            .toFormatter(Locale.ENGLISH);

    private final CsvTableExtractor csvTableExtractor;
    private final Resource statementResource;
    private final int headerRow;
    private final Integer endRow;

    public ExpenseExtractor(
            CsvTableExtractor csvTableExtractor,
            @Value("${statement.file-path:classpath:stmt.csv}") Resource statementResource,
            @Value("${statement.header-row:12}") int headerRow,
            @Value("${statement.end-row:#{null}}") Integer endRow) {
        this.csvTableExtractor = csvTableExtractor;
        this.statementResource = statementResource;
        this.headerRow = headerRow;
        this.endRow = endRow;
    }

    /**
     * Extracts expense records from the configured statement CSV resource.
     */
    public List<ExpenseRecord> extract() {
        return extractFromResource(statementResource, headerRow, endRow);
    }

    /**
     * Extracts expense records from a specific CSV resource.
     */
    public List<ExpenseRecord> extractFromResource(Resource resource, int headerRowNumber, Integer endRowNumber) {
        try {
            List<ExtractedTable> tables = csvTableExtractor.extract(resource, headerRowNumber, endRowNumber);
            List<ExpenseRecord> allExpenses = new ArrayList<>();
            for (ExtractedTable table : tables) {
                allExpenses.addAll(extractFromTable(table));
            }
            log.info("Extracted {} expense records from {}", allExpenses.size(), resource.getFilename());
            return allExpenses;
        } catch (IOException e) {
            log.error("Failed to extract expenses from CSV {}: {}", resource, e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    /**
     * Extracts expense records from an ExtractedTable domain object.
     */
    public List<ExpenseRecord> extractFromTable(ExtractedTable table) {
        List<Map<String, Object>> rowMaps = convertToRowMaps(table);
        List<ExpenseRecord> expenses = new ArrayList<>();

        for (Map<String, Object> rowMap : rowMaps) {
            String dateStr = getValueByCandidates(rowMap, "Transaction Date", "Transaction  Date", "Txn Date", "Date");
            String debitStr = getValueByCandidates(rowMap, "Debit (INR)", "Debit (₹)", "Debit", "Withdrawal (INR)", "Withdrawals");
            String creditStr = getValueByCandidates(rowMap, "Credit (INR)", "Credit (₹)", "Credit", "Deposit (INR)", "Deposits");
            String description = getValueByCandidates(rowMap, "Description/Narration", "Description", "Narration", "Particulars");

            if (dateStr == null || dateStr.isBlank()
                    || dateStr.equalsIgnoreCase("Total")
                    || dateStr.toLowerCase().contains("total")
                    || dateStr.toLowerCase().contains("please review")
                    || dateStr.toLowerCase().contains("auto-generated")) {
                continue;
            }

            // Exclude credit records
            BigDecimal creditAmount = parseAmount(creditStr);
            if (creditAmount != null && creditAmount.compareTo(BigDecimal.ZERO) > 0) {
                continue;
            }

            // Exclude empty or dash debit amounts
            if (isDashOrBlank(debitStr)) {
                continue;
            }

            BigDecimal debitAmount = parseAmount(debitStr);
            if (debitAmount == null || debitAmount.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            // Exclude descriptions indicating credits
            if (description != null) {
                String upperDesc = description.toUpperCase().trim();
                if (upperDesc.startsWith("UPI/CR/") || upperDesc.startsWith("NEFT CR") || upperDesc.startsWith("IMPS CR")) {
                    continue;
                }
            }

            LocalDate date = parseDate(dateStr);
            if (date == null) {
                continue;
            }

            String dayOfWeek = date.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH);
            String rawDesc = description != null ? description.trim() : "";
            String vendor = translateVendor(rawDesc);

            expenses.add(new ExpenseRecord(
                    date,
                    dayOfWeek,
                    rawDesc,
                    vendor,
                    debitAmount
            ));
        }

        return expenses;
    }

    /**
     * Translates raw bank description into cleaned merchant/vendor name.
     */
    public String translateVendor(String rawDescription) {
        if (rawDescription == null || rawDescription.isBlank()) {
            return "";
        }
        String desc = cleanString(rawDescription);

        // Check for UPI Lite wallet recharge / top-up
        if (desc.toUpperCase().contains("UPILITE") || desc.toUpperCase().contains("UPI LITE")) {
            return "UPI Lite Wallet";
        }

        // 1. UPI format: UPI/DR/<rrn>/<merchant_name>/...
        if (desc.toUpperCase().startsWith("UPI/")) {
            String[] parts = desc.split("/");
            if (parts.length >= 4) {
                String merchant = cleanString(parts[3]);
                if (!merchant.isEmpty()) {
                    return merchant;
                }
            } else if (parts.length == 3) {
                String merchant = cleanString(parts[2]);
                if (!merchant.isEmpty()) {
                    return merchant;
                }
            }
        }

        // 2. IMPS / NEFT transfer formats
        if ((desc.toUpperCase().startsWith("IMPS-") || desc.toUpperCase().startsWith("NEFT ")) && desc.contains(" -")) {
            String[] parts = desc.split(" -");
            if (parts.length >= 2) {
                String name = cleanString(parts[1]);
                if (!name.isEmpty()) {
                    return name;
                }
            }
        }

        return desc;
    }

    private String cleanString(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        return input.replace('\u00A0', ' ')
                .replaceAll("\\s+", " ")
                .trim();
    }

    private List<Map<String, Object>> convertToRowMaps(ExtractedTable table) {
        List<List<String>> rows = table.getRows();
        if (rows == null || rows.size() < 2) {
            return Collections.emptyList();
        }

        int headerIndex = findHeaderRowIndex(rows);
        if (headerIndex < 0 || headerIndex >= rows.size() - 1) {
            log.warn("Could not find a valid table header row in extracted table.");
            return Collections.emptyList();
        }

        List<String> headers = rows.get(headerIndex);
        List<Map<String, Object>> rowMaps = new ArrayList<>();

        for (int i = headerIndex + 1; i < rows.size(); i++) {
            List<String> row = rows.get(i);
            if (row.isEmpty() || row.stream().allMatch(String::isBlank)) {
                continue;
            }
            Map<String, Object> rowMap = new LinkedHashMap<>();
            for (int j = 0; j < headers.size(); j++) {
                String header = headers.get(j).trim();
                String value = j < row.size() ? row.get(j).trim() : "";
                rowMap.put(header, value);
            }
            rowMaps.add(rowMap);
        }

        return rowMaps;
    }

    private int findHeaderRowIndex(List<List<String>> rows) {
        for (int i = 0; i < Math.min(rows.size(), 30); i++) {
            List<String> row = rows.get(i);
            if (row == null || row.isEmpty()) {
                continue;
            }
            String joined = String.join(" ", row).toLowerCase(Locale.ENGLISH);
            boolean hasDate = joined.contains("date");
            boolean hasAmountOrDesc = joined.contains("debit") || joined.contains("credit")
                    || joined.contains("description") || joined.contains("narration")
                    || joined.contains("withdrawal") || joined.contains("particulars");
            if (hasDate && hasAmountOrDesc) {
                return i;
            }
        }
        // Fallback: if row 0 has any non-blank value, use row 0
        if (!rows.isEmpty() && rows.get(0).stream().anyMatch(s -> s != null && !s.isBlank())) {
            return 0;
        }
        return -1;
    }

    private boolean isDashOrBlank(String str) {
        if (str == null || str.isBlank()) {
            return true;
        }
        String trimmed = str.trim();
        return trimmed.equals("-") || trimmed.equals("–") || trimmed.equals("—")
                || trimmed.equalsIgnoreCase("N/A") || trimmed.equalsIgnoreCase("NA");
    }

    private String getValueByCandidates(Map<String, Object> map, String... candidates) {
        for (String candidate : candidates) {
            for (Map.Entry<String, Object> entry : map.entrySet()) {
                if (entry.getKey().replaceAll("\\s+", " ").equalsIgnoreCase(candidate.replaceAll("\\s+", " "))) {
                    Object val = entry.getValue();
                    return val != null ? val.toString().trim() : null;
                }
            }
        }
        for (String candidate : candidates) {
            for (Map.Entry<String, Object> entry : map.entrySet()) {
                if (entry.getKey().toLowerCase().contains(candidate.toLowerCase())) {
                    Object val = entry.getValue();
                    return val != null ? val.toString().trim() : null;
                }
            }
        }
        return null;
    }

    private BigDecimal parseAmount(String amountStr) {
        if (amountStr == null || isDashOrBlank(amountStr)) {
            return null;
        }
        try {
            String sanitized = amountStr.replace(",", "").replace("₹", "").replace("INR", "").trim();
            return new BigDecimal(sanitized);
        } catch (Exception e) {
            return null;
        }
    }

    private LocalDate parseDate(String dateStr) {
        try {
            return LocalDate.parse(dateStr.trim(), DATE_FORMATTER);
        } catch (Exception e) {
            return null;
        }
    }
}
