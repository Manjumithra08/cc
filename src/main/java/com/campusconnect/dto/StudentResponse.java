package com.campusconnect.dto;

import java.time.LocalDateTime;

public record StudentResponse(
        Long id,
        String name,
        String email,
        String role,
        LocalDateTime createdAt
) {
}
