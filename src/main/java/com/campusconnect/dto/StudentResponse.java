package com.campusconnect.dto;

import java.time.LocalDateTime;

public record StudentResponse(
        Integer id,
        String fullName,
        String collegeEmail,
        String rollNumber,
        String collegeName,
        String role,
        LocalDateTime createdAt
) {
}
