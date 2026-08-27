package com.abc.bsp.extractor;

import com.abc.bsp.model.ExtractedTable;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Component;
import technology.tabula.ObjectExtractor;
import technology.tabula.Page;
import technology.tabula.PageIterator;
import technology.tabula.RectangularTextContainer;
import technology.tabula.Table;
import technology.tabula.extractors.BasicExtractionAlgorithm;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Component
public class TabulaPdfExtractor {

    public List<ExtractedTable> extract(String filePath) throws IOException {
        List<ExtractedTable> extractedTables = new ArrayList<>();

        try (PDDocument document = PDDocument.load(new File(filePath))) {
            ObjectExtractor extractor = new ObjectExtractor(document);
            BasicExtractionAlgorithm algorithm = new BasicExtractionAlgorithm();

            PageIterator pages = extractor.extract();
            while (pages.hasNext()) {
                Page page = pages.next();
                List<Table> tables = algorithm.extract(page);

                for (Table table : tables) {
                    List<List<String>> tableModelRows = new ArrayList<>();

                    for (List<RectangularTextContainer> row : table.getRows()) {
                        List<String> rowData = new ArrayList<>();
                        for (RectangularTextContainer cell : row) {
                            String cellText = cell.getText().replace("\r", " ").replace("\n", " ").trim();
                            rowData.add(cellText);
                        }

                        if (!rowData.isEmpty()) {
                            tableModelRows.add(rowData);
                        }
                    }
                    // Add the generic model to our list
                    extractedTables.add(new ExtractedTable(page.getPageNumber(), tableModelRows));
                }
            }
        }
        return extractedTables;
    }
}
