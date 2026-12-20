package com.campusconnect.dto;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresInMinutes,
        StudentResponse student
) {
}
