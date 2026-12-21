package com.campusconnect.dto;

import java.time.LocalDateTime;

public record WishlistItemResponse(
        Integer id,
        ProductResponse product,
        LocalDateTime createdAt
) {
}
