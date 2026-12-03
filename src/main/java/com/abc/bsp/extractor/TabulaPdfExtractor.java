package com.abc.bsp.extractor;

import com.abc.bsp.model.ExtractedTable;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;
import technology.tabula.ObjectExtractor;
import technology.tabula.Page;
import technology.tabula.PageIterator;
import technology.tabula.RectangularTextContainer;
import technology.tabula.Table;
import technology.tabula.extractors.BasicExtractionAlgorithm;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

@Component
public class TabulaPdfExtractor {

    private final ResourceLoader resourceLoader;

    public TabulaPdfExtractor(ResourceLoader resourceLoader) {
        this.resourceLoader = resourceLoader;
    }

    public List<ExtractedTable> extract(Resource resource) throws IOException {
        List<ExtractedTable> extractedTables = new ArrayList<>();

        try (InputStream inputStream = resource.getInputStream();
             PDDocument document = PDDocument.load(inputStream)) {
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

    public List<ExtractedTable> extract(String filePath) throws IOException {
        Resource resource = resourceLoader.getResource(filePath.startsWith("classpath:") ? filePath : "classpath:" + filePath);
        return extract(resource);
    }
}
