package com.abc.bsp.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Configuration binding class for external vendor category mapping.
 */
public class VendorCategoryConfig {

    private String defaultCategory = "Other";
    private Map<String, List<String>> categories = new LinkedHashMap<>();

    public VendorCategoryConfig() {
    }

    public VendorCategoryConfig(String defaultCategory, Map<String, List<String>> categories) {
        this.defaultCategory = defaultCategory != null ? defaultCategory : "Other";
        this.categories = categories != null ? categories : new LinkedHashMap<>();
    }

    public String getDefaultCategory() {
        return defaultCategory;
    }

    public void setDefaultCategory(String defaultCategory) {
        this.defaultCategory = defaultCategory;
    }

    public Map<String, List<String>> getCategories() {
        return categories != null ? categories : Collections.emptyMap();
    }

    public void setCategories(Map<String, List<String>> categories) {
        this.categories = categories;
    }
}
