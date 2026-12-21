package com.campusconnect.dto;

import java.math.BigDecimal;

/**
 * Normalized inputs for product search / filtering.
 * No stock filter: the verified products table has no stock column.
 */
public record ProductSearchQuery(
        String q,
        Integer categoryId,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        int page,
        int size,
        String sortBy,
        String direction
) {
}
