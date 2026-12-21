package com.campusconnect.dto;

public record CategoryResponse(
        Integer id,
        String name,
        long productCount
) {
}
