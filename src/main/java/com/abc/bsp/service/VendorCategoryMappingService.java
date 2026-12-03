package com.abc.bsp.service;

import com.abc.bsp.model.VendorCategoryConfig;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.util.*;

/**
 * Service that loads vendor-to-category mappings from an external YAML file
 * and classifies transactions based on exact or keyword matching.
 */
@Service
public class VendorCategoryMappingService {

    private static final Logger log = LoggerFactory.getLogger(VendorCategoryMappingService.class);

    private final ResourceLoader resourceLoader;
    private final String mappingPath;

    private String defaultCategory = "Other";
    // Category -> List of matching keywords/vendor names (all upper-cased)
    private final Map<String, List<String>> categoryRules = new LinkedHashMap<>();

    public VendorCategoryMappingService(
            ResourceLoader resourceLoader,
            @Value("${pipeline.vendor-mapping-path:classpath:vendor-categories.yml}") String mappingPath) {
        this.resourceLoader = resourceLoader;
        this.mappingPath = mappingPath;
    }

    @PostConstruct
    public void init() {
        loadMapping(mappingPath);
    }

    public synchronized void loadMapping(String path) {
        try {
            Resource resource = resourceLoader.getResource(path);
            if (!resource.exists()) {
                log.warn("Vendor mapping file not found at: {}. Using default fallback.", path);
                return;
            }
            try (InputStream is = resource.getInputStream()) {
                loadMapping(is);
            }
            log.info("Successfully loaded vendor category mappings from: {}", path);
        } catch (Exception e) {
            log.error("Failed to load vendor category mappings from [{}]: {}", path, e.getMessage(), e);
        }
    }

    @SuppressWarnings("unchecked")
    public synchronized void loadMapping(InputStream inputStream) {
        Yaml yaml = new Yaml();
        Map<String, Object> data = yaml.load(inputStream);
        if (data == null) {
            return;
        }

        categoryRules.clear();

        Object defaultCatObj = data.get("default-category");
        if (defaultCatObj != null) {
            this.defaultCategory = defaultCatObj.toString().trim();
        }

        Object categoriesObj = data.get("categories");
        if (categoriesObj instanceof Map<?, ?> rawMap) {
            for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
                String category = entry.getKey().toString().trim();
                List<String> keywords = new ArrayList<>();
                if (entry.getValue() instanceof List<?> list) {
                    for (Object item : list) {
                        if (item != null) {
                            String kw = normalize(item.toString());
                            if (!kw.isEmpty()) {
                                keywords.add(kw);
                            }
                        }
                    }
                }
                categoryRules.put(category, keywords);
            }
        }
    }

    /**
     * Normalizes a string by replacing non-breaking spaces and collapsing multiple
     * whitespace characters into a single space, then trimming and uppercase-normalizing.
     */
    public String normalize(String str) {
        if (str == null || str.isBlank()) {
            return "";
        }
        return str.replace('\u00A0', ' ')
                .replaceAll("\\s+", " ")
                .trim()
                .toUpperCase(Locale.ENGLISH);
    }

    /**
     * Classifies a vendor name and/or raw description into an expense category.
     *
     * Matching precedence:
     * 1. Exact match against vendor name (whitespace-normalized).
     * 2. Substring match against vendor name.
     * 3. Substring match against raw description.
     * 4. Default category.
     */
    public String classify(String vendor, String rawDescription) {
        String normalizedVendor = normalize(vendor);
        String normalizedDesc = normalize(rawDescription);

        // 1. Exact match against vendor
        if (!normalizedVendor.isEmpty()) {
            for (Map.Entry<String, List<String>> entry : categoryRules.entrySet()) {
                for (String rule : entry.getValue()) {
                    if (normalizedVendor.equals(rule)) {
                        return entry.getKey();
                    }
                }
            }
        }

        // 2. Substring match against vendor (bidirectional)
        if (!normalizedVendor.isEmpty()) {
            for (Map.Entry<String, List<String>> entry : categoryRules.entrySet()) {
                for (String rule : entry.getValue()) {
                    if (normalizedVendor.contains(rule) || (rule.length() > 3 && rule.contains(normalizedVendor))) {
                        return entry.getKey();
                    }
                }
            }
        }

        // 3. Substring match against raw description
        if (!normalizedDesc.isEmpty()) {
            for (Map.Entry<String, List<String>> entry : categoryRules.entrySet()) {
                for (String rule : entry.getValue()) {
                    if (normalizedDesc.contains(rule)) {
                        return entry.getKey();
                    }
                }
            }
        }

        return defaultCategory;
    }

    public String getDefaultCategory() {
        return defaultCategory;
    }

    public Map<String, List<String>> getCategoryRules() {
        return Collections.unmodifiableMap(categoryRules);
    }
}
