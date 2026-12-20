package com.campusconnect.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @JsonAlias({"college_email", "email"})
        @NotBlank(message = "College email is required")
        @Email(message = "College email must be a valid address")
        String collegeEmail,

        @NotBlank(message = "Password is required")
        String password
) {
}
