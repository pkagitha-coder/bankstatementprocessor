package com.abc.bsp.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Domain model representing a classified expense record.
 */
public record CategorizedExpenseRecord(
        LocalDate date,
        String dayOfWeek,
        String rawDescription,
        String vendor,
        String category,
        BigDecimal amount
) {
}
