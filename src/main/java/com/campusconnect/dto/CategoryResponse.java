package com.campusconnect.dto;

public record CategoryResponse(
        Long id,
        String name,
        String description,
        long productCount
) {
}
