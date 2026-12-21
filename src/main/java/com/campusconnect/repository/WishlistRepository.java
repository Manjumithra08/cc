package com.campusconnect.repository;

import com.campusconnect.domain.WishlistItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WishlistRepository extends JpaRepository<WishlistItem, Integer> {

    @EntityGraph(attributePaths = {"product", "product.category", "product.seller"})
    @Query("select w from WishlistItem w where w.student.id = :studentId order by w.createdAt desc, w.id desc")
    List<WishlistItem> findDetailedByStudentId(@Param("studentId") Integer studentId);

    @Query("select w from WishlistItem w where w.student.id = :studentId and w.product.id = :productId")
    Optional<WishlistItem> findByStudentAndProduct(@Param("studentId") Integer studentId,
                                                   @Param("productId") Integer productId);

    boolean existsByStudentIdAndProductId(Integer studentId, Integer productId);

    @Modifying
    @Query("delete from WishlistItem w where w.product.id = :productId")
    int deleteByProductId(@Param("productId") Integer productId);

    @Modifying
    @Query("delete from WishlistItem w where w.student.id = :studentId and w.product.id = :productId")
    int deleteByStudentAndProduct(@Param("studentId") Integer studentId, @Param("productId") Integer productId);

    long countByStudentId(Integer studentId);
}
