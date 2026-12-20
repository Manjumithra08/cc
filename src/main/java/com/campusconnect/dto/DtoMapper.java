package com.campusconnect.dto;

import com.campusconnect.domain.Category;
import com.campusconnect.domain.Product;
import com.campusconnect.domain.Role;
import com.campusconnect.domain.Student;
import com.campusconnect.domain.WishlistItem;

import java.util.List;

/**
 * Maps JPA entities to API DTOs. Never exposes password hashes.
 */
public final class DtoMapper {

    private DtoMapper() {
    }

    public static StudentResponse toStudent(Student student, Role role) {
        if (student == null) {
            return null;
        }
        return new StudentResponse(
                student.getId(),
                student.getFullName(),
                student.getCollegeEmail(),
                student.getRollNumber(),
                student.getCollegeName(),
                role == null ? null : role.name(),
                student.getCreatedAt());
    }

    public static CategorySummary toCategorySummary(Category category) {
        if (category == null) {
            return null;
        }
        return new CategorySummary(category.getId(), category.getName());
    }

    public static CategoryResponse toCategory(Category category, long productCount) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getDescription(),
                productCount);
    }

    public static ProductResponse toProduct(Product product) {
        if (product == null) {
            return null;
        }
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getImageUrl(),
                product.getStock(),
                toCategorySummary(product.getCategory()),
                product.getOwner() == null ? null : product.getOwner().getId(),
                product.getOwner() == null ? null : product.getOwner().getFullName(),
                product.getCreatedAt(),
                product.getUpdatedAt());
    }

    public static List<ProductResponse> toProducts(List<Product> products) {
        return products.stream().map(DtoMapper::toProduct).toList();
    }

    public static WishlistItemResponse toWishlistItem(WishlistItem item) {
        return new WishlistItemResponse(item.getId(), toProduct(item.getProduct()), item.getCreatedAt());
    }
}
