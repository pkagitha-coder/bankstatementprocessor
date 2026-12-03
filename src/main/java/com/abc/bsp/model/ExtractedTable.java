package com.abc.bsp.model;

import java.util.List;

public class ExtractedTable {
    private final int pageNumber;
    private final List<List<String>> rows;

    public ExtractedTable(int pageNumber, List<List<String>> rows) {
        this.pageNumber = pageNumber;
        this.rows = rows;
    }

    public int getPageNumber() {
        return pageNumber;
    }

    public List<List<String>> getRows() {
        return rows;
    }
}
