package com.campusconnect.dto;

import java.time.LocalDateTime;

public record WishlistItemResponse(
        Long id,
        ProductResponse product,
        LocalDateTime createdAt
) {
}
