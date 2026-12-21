package com.campusconnect.dto;

import com.campusconnect.domain.ProductCondition;
import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProductRequest(
        @JsonAlias("product_name")
        @NotBlank(message = "Product name is required")
        @Size(max = 150, message = "Product name must be at most 150 characters")
        String name,

        @Size(max = 65535, message = "Description must be at most 65535 characters")
        String description,

        @NotNull(message = "Price is required")
        @DecimalMin(value = "0.00", message = "Price must not be negative")
        @Digits(integer = 8, fraction = 2, message = "Price must fit DECIMAL(10,2): at most 8 integer digits and 2 decimals")
        BigDecimal price,

        @JsonAlias("product_condition")
        @NotNull(message = "Product condition is required (New or Used)")
        ProductCondition condition,

        @JsonAlias({"image_path", "imageUrl", "image_url"})
        @Size(max = 500, message = "Image path must be at most 500 characters")
        String imagePath,

        @JsonAlias("category_id")
        Integer categoryId
) {
}
