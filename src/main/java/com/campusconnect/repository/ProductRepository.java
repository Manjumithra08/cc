package com.campusconnect.repository;

import com.campusconnect.domain.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.lang.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    @EntityGraph(attributePaths = {"category", "owner"})
    Optional<Product> findDetailedById(Long id);

    @EntityGraph(attributePaths = {"category", "owner"})
    List<Product> findAllByIdIn(Collection<Long> ids);

    @Override
    @EntityGraph(attributePaths = {"category", "owner"})
    Page<Product> findAll(@Nullable Specification<Product> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"category", "owner"})
    Page<Product> findByOwnerId(Long ownerId, Pageable pageable);

    long countByCategoryId(Long categoryId);

    /**
     * Product ids ordered by how many students saved them (most wanted first).
     * Used as the deterministic fallback when the ML recommendation service is unavailable.
     */
    @Query("select w.product.id from WishlistItem w group by w.product.id order by count(w) desc, w.product.id asc")
    List<Long> findProductIdsByPopularity(Pageable pageable);

    @Query("select p.id from Product p order by p.createdAt desc, p.id desc")
    List<Long> findNewestProductIds(Pageable pageable);

    @Query("select p.category.id, count(p) from Product p where p.category.id in :categoryIds group by p.category.id")
    List<Object[]> countByCategoryIds(@Param("categoryIds") Collection<Long> categoryIds);
}
