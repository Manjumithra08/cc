package com.campusconnect.service;

import com.campusconnect.domain.Category;
import com.campusconnect.dto.CategoryRequest;
import com.campusconnect.dto.CategoryResponse;
import com.campusconnect.dto.DtoMapper;
import com.campusconnect.exception.BadRequestException;
import com.campusconnect.exception.DuplicateResourceException;
import com.campusconnect.exception.ResourceNotFoundException;
import com.campusconnect.repository.CategoryRepository;
import com.campusconnect.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public CategoryService(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listAll() {
        List<Category> categories = categoryRepository.findAll();
        if (categories.isEmpty()) {
            return List.of();
        }
        Map<Long, Long> counts = new HashMap<>();
        List<Long> ids = categories.stream().map(Category::getId).toList();
        for (Object[] row : productRepository.countByCategoryIds(ids)) {
            counts.put((Long) row[0], ((Number) row[1]).longValue());
        }
        return categories.stream()
                .sorted(java.util.Comparator.comparing(Category::getName, String.CASE_INSENSITIVE_ORDER))
                .map(category -> DtoMapper.toCategory(category, counts.getOrDefault(category.getId(), 0L)))
                .toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponse getById(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category", id));
        return DtoMapper.toCategory(category, productRepository.countByCategoryId(id));
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        String name = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("A category named '" + name + "' already exists");
        }
        Category category = new Category();
        category.setName(name);
        category.setDescription(trimToNull(request.description()));
        Category saved = categoryRepository.save(category);
        return DtoMapper.toCategory(saved, 0L);
    }

    @Transactional
    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category", id));
        String name = request.name().trim();
        categoryRepository.findByNameIgnoreCase(name)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new DuplicateResourceException("A category named '" + name + "' already exists");
                });
        category.setName(name);
        category.setDescription(trimToNull(request.description()));
        Category saved = categoryRepository.save(category);
        return DtoMapper.toCategory(saved, productRepository.countByCategoryId(id));
    }

    @Transactional
    public void delete(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category", id));
        long productCount = productRepository.countByCategoryId(id);
        if (productCount > 0) {
            throw new BadRequestException(
                    "Category " + id + " still has " + productCount + " product(s); reassign or remove them first");
        }
        categoryRepository.delete(category);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
