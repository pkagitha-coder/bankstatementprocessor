package com.abc.bsp.extractor;

import com.abc.bsp.model.ExtractedTable;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Component
public class CsvTableExtractor {

    private final ResourceLoader resourceLoader;

    public CsvTableExtractor(ResourceLoader resourceLoader) {
        this.resourceLoader = resourceLoader;
    }

    /**
     * Extracts all rows from the CSV resource starting from the first row to EOF.
     */
    public List<ExtractedTable> extract(Resource resource) throws IOException {
        return extract(resource, 1, null);
    }

    /**
     * Extracts rows from the CSV resource starting from the specified 1-based header row number to EOF.
     */
    public List<ExtractedTable> extract(Resource resource, int headerRowNumber) throws IOException {
        return extract(resource, headerRowNumber, null);
    }

    /**
     * Extracts rows from the CSV resource starting from headerRowNumber up to optional endRowNumber (inclusive, 1-based).
     * If endRowNumber is null or <= 0, processing continues until EOF.
     */
    public List<ExtractedTable> extract(Resource resource, int headerRowNumber, Integer endRowNumber) throws IOException {
        try (InputStream inputStream = resource.getInputStream()) {
            return extract(inputStream, headerRowNumber, endRowNumber);
        }
    }

    /**
     * Extracts all rows from an InputStream starting from the first row to EOF.
     */
    public List<ExtractedTable> extract(InputStream inputStream) throws IOException {
        return extract(inputStream, 1, null);
    }

    /**
     * Extracts rows from an InputStream starting from the specified 1-based header row number to EOF.
     */
    public List<ExtractedTable> extract(InputStream inputStream, int headerRowNumber) throws IOException {
        return extract(inputStream, headerRowNumber, null);
    }

    /**
     * Extracts rows from an InputStream starting from headerRowNumber up to optional endRowNumber (inclusive, 1-based).
     * If endRowNumber is null or <= 0, processing continues until EOF.
     */
    public List<ExtractedTable> extract(InputStream inputStream, int headerRowNumber, Integer endRowNumber) throws IOException {
        int startRow = Math.max(1, headerRowNumber);
        if (endRowNumber != null && endRowNumber > 0 && endRowNumber < startRow) {
            return Collections.emptyList();
        }

        List<List<String>> tableRows = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
             CSVParser csvParser = new CSVParser(reader, CSVFormat.DEFAULT)) {

            int currentRow = 1;
            for (CSVRecord record : csvParser) {
                if (currentRow >= startRow) {
                    if (endRowNumber != null && endRowNumber > 0 && currentRow > endRowNumber) {
                        break;
                    }

                    List<String> rowData = new ArrayList<>();
                    for (String value : record) {
                        rowData.add(value != null ? value.trim() : "");
                    }

                    if (!rowData.isEmpty()) {
                        tableRows.add(rowData);
                    }
                }
                currentRow++;
            }
        }

        if (tableRows.isEmpty()) {
            return Collections.emptyList();
        }

        return List.of(new ExtractedTable(1, tableRows));
    }

    /**
     * Extracts all rows from the CSV file path starting from the first row to EOF.
     */
    public List<ExtractedTable> extract(String filePath) throws IOException {
        return extract(filePath, 1, null);
    }

    /**
     * Extracts rows from the CSV file path starting from the specified 1-based header row number to EOF.
     */
    public List<ExtractedTable> extract(String filePath, int headerRowNumber) throws IOException {
        return extract(filePath, headerRowNumber, null);
    }

    /**
     * Extracts rows from the CSV file path starting from headerRowNumber up to optional endRowNumber (inclusive, 1-based).
     */
    public List<ExtractedTable> extract(String filePath, int headerRowNumber, Integer endRowNumber) throws IOException {
        Resource resource = resourceLoader.getResource(filePath.startsWith("classpath:") ? filePath : "classpath:" + filePath);
        return extract(resource, headerRowNumber, endRowNumber);
    }
}
