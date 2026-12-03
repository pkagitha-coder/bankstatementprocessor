package com.abc.bsp.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Domain model representing an extracted expense record.
 */
public record ExpenseRecord(
        LocalDate date,
        String dayOfWeek,
        String rawDescription,
        String vendor,
        BigDecimal amount
) {
}
