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

public interface ProductRepository extends JpaRepository<Product, Integer>, JpaSpecificationExecutor<Product> {

    @EntityGraph(attributePaths = {"category", "seller"})
    Optional<Product> findDetailedById(Integer id);

    @EntityGraph(attributePaths = {"category", "seller"})
    List<Product> findAllByIdIn(Collection<Integer> ids);

    @Override
    @EntityGraph(attributePaths = {"category", "seller"})
    Page<Product> findAll(@Nullable Specification<Product> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"category", "seller"})
    Page<Product> findBySellerId(Integer sellerId, Pageable pageable);

    long countByCategoryId(Integer categoryId);

    @Query("select w.product.id from WishlistItem w group by w.product.id order by count(w) desc, w.product.id asc")
    List<Integer> findProductIdsByPopularity(Pageable pageable);

    @Query("select p.id from Product p order by p.createdAt desc, p.id desc")
    List<Integer> findNewestProductIds(Pageable pageable);

    @Query("select p.category.id, count(p) from Product p where p.category.id in :categoryIds group by p.category.id")
    List<Object[]> countByCategoryIds(@Param("categoryIds") Collection<Integer> categoryIds);
}
