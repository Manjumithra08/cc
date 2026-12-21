package com.campusconnect.dto;

import com.campusconnect.domain.ProductCondition;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductResponse(
        Integer id,
        String name,
        String description,
        BigDecimal price,
        ProductCondition condition,
        String imagePath,
        CategorySummary category,
        Integer sellerId,
        String sellerName,
        LocalDateTime createdAt
) {
}
