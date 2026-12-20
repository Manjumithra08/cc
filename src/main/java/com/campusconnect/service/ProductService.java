package com.campusconnect.service;

import com.campusconnect.config.AdminProperties;
import com.campusconnect.domain.Category;
import com.campusconnect.domain.Product;
import com.campusconnect.domain.Student;
import com.campusconnect.dto.DtoMapper;
import com.campusconnect.dto.PageResponse;
import com.campusconnect.dto.ProductRequest;
import com.campusconnect.dto.ProductResponse;
import com.campusconnect.dto.ProductSearchQuery;
import com.campusconnect.exception.ResourceNotFoundException;
import com.campusconnect.repository.CategoryRepository;
import com.campusconnect.repository.ProductRepository;
import com.campusconnect.repository.ProductSpecifications;
import com.campusconnect.repository.WishlistRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
public class ProductService {

    public static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> SORTABLE_FIELDS = Set.of("createdAt", "updatedAt", "price", "name", "id", "stock");

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final WishlistRepository wishlistRepository;
    private final AdminProperties adminProperties;

    public ProductService(ProductRepository productRepository,
                          CategoryRepository categoryRepository,
                          WishlistRepository wishlistRepository,
                          AdminProperties adminProperties) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.wishlistRepository = wishlistRepository;
        this.adminProperties = adminProperties;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> search(ProductSearchQuery query) {
        int size = Math.min(Math.max(query.size(), 1), MAX_PAGE_SIZE);
        int page = Math.max(query.page(), 0);
        Pageable pageable = PageRequest.of(page, size, resolveSort(query.sortBy(), query.direction()));
        Page<Product> result = productRepository.findAll(ProductSpecifications.build(query), pageable);
        return PageResponse.of(result, DtoMapper::toProduct);
    }

    @Transactional(readOnly = true)
    public ProductResponse getById(Long id) {
        Product product = productRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));
        return DtoMapper.toProduct(product);
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> listByOwner(Long ownerId, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize,
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")));
        Page<Product> result = productRepository.findByOwnerId(ownerId, pageable);
        return PageResponse.of(result, DtoMapper::toProduct);
    }

    @Transactional
    public ProductResponse create(ProductRequest request, Student owner) {
        Product product = new Product();
        applyRequest(product, request);
        product.setOwner(owner);
        Product saved = productRepository.save(product);
        return DtoMapper.toProduct(saved);
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request, Student actor) {
        Product product = productRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));
        assertCanModify(product, actor);
        applyRequest(product, request);
        Product saved = productRepository.save(product);
        return DtoMapper.toProduct(saved);
    }

    @Transactional
    public void delete(Long id, Student actor) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product", id));
        assertCanModify(product, actor);
        // Remove wishlist references first so the delete never violates foreign keys.
        wishlistRepository.deleteByProductId(id);
        productRepository.delete(product);
    }

    private void applyRequest(Product product, ProductRequest request) {
        product.setName(request.name().trim());
        product.setDescription(trimToNull(request.description()));
        product.setPrice(request.price());
        product.setImageUrl(trimToNull(request.imageUrl()));
        product.setStock(request.stock() == null ? 0 : request.stock());

        if (request.categoryId() != null) {
            Category category = categoryRepository.findById(request.categoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category", request.categoryId()));
            product.setCategory(category);
        } else {
            product.setCategory(null);
        }
    }

    private void assertCanModify(Product product, Student actor) {
        boolean isOwner = product.getOwner() != null && product.getOwner().getId().equals(actor.getId());
        if (!adminProperties.isAdmin(actor.getCollegeEmail()) && !isOwner) {
            throw new AccessDeniedException("You can only modify your own products");
        }
    }

    private Sort resolveSort(String sortBy, String direction) {
        String property = (sortBy != null && SORTABLE_FIELDS.contains(sortBy)) ? sortBy : "createdAt";
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort sort = Sort.by(dir, property);
        if (!"id".equals(property)) {
            sort = sort.and(Sort.by(dir, "id"));
        }
        return sort;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
