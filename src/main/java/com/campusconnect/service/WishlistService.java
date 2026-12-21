package com.campusconnect.service;

import com.campusconnect.domain.Product;
import com.campusconnect.domain.Student;
import com.campusconnect.domain.WishlistItem;
import com.campusconnect.dto.DtoMapper;
import com.campusconnect.dto.WishlistItemResponse;
import com.campusconnect.exception.DuplicateResourceException;
import com.campusconnect.exception.ResourceNotFoundException;
import com.campusconnect.repository.ProductRepository;
import com.campusconnect.repository.WishlistRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class WishlistService {

    private final WishlistRepository wishlistRepository;
    private final ProductRepository productRepository;

    public WishlistService(WishlistRepository wishlistRepository, ProductRepository productRepository) {
        this.wishlistRepository = wishlistRepository;
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public List<WishlistItemResponse> listForStudent(Student student) {
        return wishlistRepository.findDetailedByStudentId(student.getId()).stream()
                .map(DtoMapper::toWishlistItem)
                .toList();
    }

    @Transactional(readOnly = true)
    public long countForStudent(Student student) {
        return wishlistRepository.countByStudentId(student.getId());
    }

    @Transactional
    public WishlistItemResponse add(Student student, Integer productId) {
        Product product = productRepository.findDetailedById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", productId));
        if (wishlistRepository.existsByStudentIdAndProductId(student.getId(), productId)) {
            throw new DuplicateResourceException("Product " + productId + " is already in your wishlist");
        }
        WishlistItem item = new WishlistItem();
        item.setStudent(student);
        item.setProduct(product);
        WishlistItem saved = wishlistRepository.save(item);
        return DtoMapper.toWishlistItem(saved);
    }

    @Transactional
    public void remove(Student student, Integer productId) {
        int deleted = wishlistRepository.deleteByStudentAndProduct(student.getId(), productId);
        if (deleted == 0) {
            throw new ResourceNotFoundException("Wishlist item for product " + productId);
        }
    }
}
