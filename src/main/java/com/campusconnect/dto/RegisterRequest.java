package com.campusconnect.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @JsonAlias({"full_name", "name"})
        @NotBlank(message = "Full name is required")
        @Size(max = 100, message = "Full name must be at most 100 characters")
        String fullName,

        @JsonAlias({"college_email", "email"})
        @NotBlank(message = "College email is required")
        @Email(message = "College email must be a valid address")
        @Size(max = 255, message = "College email must be at most 255 characters")
        String collegeEmail,

        @JsonAlias("roll_number")
        @NotBlank(message = "Roll number is required")
        @Size(max = 50, message = "Roll number must be at most 50 characters")
        String rollNumber,

        @JsonAlias("college_name")
        @NotBlank(message = "College name is required")
        @Size(max = 150, message = "College name must be at most 150 characters")
        String collegeName,

        @NotBlank(message = "Password is required")
        @Size(min = 6, max = 72, message = "Password must be between 6 and 72 characters")
        String password
) {
}
