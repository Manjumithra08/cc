package com.campusconnect.repository;

import com.campusconnect.domain.WishlistItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WishlistRepository extends JpaRepository<WishlistItem, Long> {

    @EntityGraph(attributePaths = {"product", "product.category", "product.owner"})
    @Query("select w from WishlistItem w where w.student.id = :studentId order by w.createdAt desc, w.id desc")
    List<WishlistItem> findDetailedByStudentId(@Param("studentId") Long studentId);

    @Query("select w from WishlistItem w where w.student.id = :studentId and w.product.id = :productId")
    Optional<WishlistItem> findByStudentAndProduct(@Param("studentId") Long studentId, @Param("productId") Long productId);

    boolean existsByStudentIdAndProductId(Long studentId, Long productId);

    @Modifying
    @Query("delete from WishlistItem w where w.product.id = :productId")
    int deleteByProductId(@Param("productId") Long productId);

    @Modifying
    @Query("delete from WishlistItem w where w.student.id = :studentId and w.product.id = :productId")
    int deleteByStudentAndProduct(@Param("studentId") Long studentId, @Param("productId") Long productId);

    long countByStudentId(Long studentId);
}
