package com.campusconnect.dto;

import java.math.BigDecimal;

/**
 * Normalized inputs for product search / filtering.
 */
public record ProductSearchQuery(
        String q,
        Long categoryId,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        Boolean inStock,
        int page,
        int size,
        String sortBy,
        String direction
) {
}
