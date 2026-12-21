package com.campusconnect.repository;

import com.campusconnect.domain.Product;
import com.campusconnect.dto.ProductSearchQuery;
import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;

/**
 * Builds dynamic WHERE clauses for product search:
 * keyword (product_name/description), category, and price range.
 * Uses JPA Criteria so it works unchanged on MySQL.
 */
public final class ProductSpecifications {

    private ProductSpecifications() {
    }

    public static Specification<Product> build(ProductSearchQuery query) {
        Specification<Product> spec = (root, cq, cb) -> cb.conjunction();

        if (query.q() != null && !query.q().isBlank()) {
            String pattern = "%" + escapeLike(query.q().trim().toLowerCase(Locale.ROOT)) + "%";
            spec = spec.and((root, cq, cb) -> cb.or(
                    cb.like(cb.lower(root.get("name")), pattern, '\\'),
                    cb.like(cb.lower(root.get("description")), pattern, '\\')));
        }

        if (query.categoryId() != null) {
            spec = spec.and((root, cq, cb) -> cb.equal(root.get("category").get("id"), query.categoryId()));
        }

        if (query.minPrice() != null) {
            spec = spec.and((root, cq, cb) -> cb.greaterThanOrEqualTo(root.get("price"), query.minPrice()));
        }

        if (query.maxPrice() != null) {
            spec = spec.and((root, cq, cb) -> cb.lessThanOrEqualTo(root.get("price"), query.maxPrice()));
        }

        return spec;
    }

    private static String escapeLike(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
