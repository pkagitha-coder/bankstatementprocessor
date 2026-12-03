package com.abc.bsp.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VendorCategoryMappingServiceTest {

    private VendorCategoryMappingService service;

    @BeforeEach
    void setUp() {
        service = new VendorCategoryMappingService(new DefaultResourceLoader(), "classpath:vendor-categories.yml");
    }

    @Test
    void testLoadFromYamlStreamAndClassify() {
        String yamlContent = """
                default-category: Miscellaneous
                categories:
                  Meat & Seafood:
                    - CITY MEAT SHOP
                    - FRESH POULTRY
                  Groceries:
                    - FRESH GROCERY MART
                    - QUICK MART
                    - SUPERMARKET
                  Dining:
                    - BISTRO
                    - CORNER CAFE
                  Fuel:
                    - FILLING STATION
                  Utility:
                    - CITY POWER UTILITY
                """;

        service.loadMapping(new ByteArrayInputStream(yamlContent.getBytes(StandardCharsets.UTF_8)));

        // Exact match
        assertEquals("Meat & Seafood", service.classify("CITY MEAT SHOP", "UPI/DR/123/CITY MEAT SHOP"));

        // Substring match in vendor
        assertEquals("Groceries", service.classify("QUICK MART ONLINE", "UPI/DR/456/QUICK MART"));
        assertEquals("Groceries", service.classify("CENTRAL SUPERMARKET", "UPI/DR/789/SUPERMARKET"));

        // Substring match in raw description
        assertEquals("Dining", service.classify("UNKNOWN VENDOR", "UPI/DR/111/DOWNTOWN BISTRO/STATICQR"));

        // Fuel match
        assertEquals("Fuel", service.classify("HIGHWAY FILLING STATION", "UPI/DR/999/FILLING STATION"));

        // Trailing and multiple consecutive spaces normalization
        assertEquals("Utility", service.classify("  CITY POWER   UTILITY  ", "UPI/DR/999/CITY POWER  UTILITY"));

        // Unmatched fallback to default
        assertEquals("Miscellaneous", service.classify("SOME RANDOM MERCHANT", "UPI/DR/000/UNKNOWN"));
    }

    @Test
    void testWhitespaceAndTrailingSpacesNormalization() {
        service.init();

        // Extra internal spaces in extracted vendor matching single space in YAML rule
        assertEquals("Utility", service.classify("CITY POWER  UTILITY", ""));
        assertEquals("Vegetables & Fruits", service.classify("FARM  FRESH  PRODUCE", ""));
        assertEquals("Shopping", service.classify("  APPAREL EMPORIUM  ", ""));
        assertEquals("Groceries", service.classify("FRESH GROCERY MART   ", ""));

        // Non-breaking space
        assertEquals("Utility", service.classify("CITY\u00A0POWER\u00A0UTILITY", ""));
    }

    @Test
    void testClasspathConfigurationLoads() {
        service.init();

        assertEquals("Meat & Seafood", service.classify("CITY MEAT SHOP", ""));
        assertEquals("Groceries", service.classify("FRESH GROCERY MART", ""));
        assertEquals("Dining", service.classify("CORNER CAFE", ""));
        assertEquals("Other", service.classify("NON_EXISTENT_VENDOR_12345", ""));
    }
}
