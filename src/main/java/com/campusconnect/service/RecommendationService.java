package com.campusconnect.service;

import com.campusconnect.config.RecommendationProperties;
import com.campusconnect.domain.Product;
import com.campusconnect.domain.Student;
import com.campusconnect.dto.DtoMapper;
import com.campusconnect.dto.ProductResponse;
import com.campusconnect.dto.RecommendationResponse;
import com.campusconnect.exception.ServiceUnavailableException;
import com.campusconnect.recommendation.MlRecommendationResponse;
import com.campusconnect.recommendation.RecommendationClient;
import com.campusconnect.repository.ProductRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Orchestrates recommendations for a student:
 * 1. Ask the external FastAPI ML service ({@code source = "fastapi-ml"}).
 * 2. If it is unavailable / empty, fall back to most-wishlisted then newest products
 *    ({@code source = "popular-fallback"}), unless fallback is disabled.
 */
@Service
public class RecommendationService {

    public static final String SOURCE_ML = "fastapi-ml";
    public static final String SOURCE_FALLBACK = "popular-fallback";

    private static final int MAX_TOP_K = 50;

    private final RecommendationClient recommendationClient;
    private final RecommendationProperties properties;
    private final ProductRepository productRepository;

    public RecommendationService(RecommendationClient recommendationClient,
                                 RecommendationProperties properties,
                                 ProductRepository productRepository) {
        this.recommendationClient = recommendationClient;
        this.properties = properties;
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public RecommendationResponse recommendFor(Student student, Integer topK) {
        int limit = normalizeTopK(topK);

        Optional<MlRecommendationResponse> reply = recommendationClient.fetchRecommendations(student.getId(), limit);
        if (reply.isPresent() && reply.get().recommendations() != null && !reply.get().recommendations().isEmpty()) {
            List<Long> ids = reply.get().recommendations().stream()
                    .map(MlRecommendationResponse.MlRecommendationItem::productId)
                    .filter(java.util.Objects::nonNull)
                    .distinct()
                    .limit(limit)
                    .toList();
            List<Product> products = loadPreservingOrder(ids);
            if (!products.isEmpty()) {
                String model = reply.get().modelVersion();
                return new RecommendationResponse(
                        student.getId(),
                        SOURCE_ML,
                        DtoMapper.toProducts(products),
                        model == null ? "Recommendations from the CampusConnect ML service"
                                : "Recommendations from the CampusConnect ML service (model " + model + ")");
            }
        }

        if (!properties.fallbackEnabled()) {
            throw new ServiceUnavailableException("Recommendation service is unavailable and fallback is disabled");
        }

        List<Product> fallback = popularFallback(limit);
        return new RecommendationResponse(
                student.getId(),
                SOURCE_FALLBACK,
                DtoMapper.toProducts(fallback),
                "Recommendation service unavailable; showing popular CampusConnect products instead");
    }

    private int normalizeTopK(Integer topK) {
        int requested = topK == null ? properties.topK() : topK;
        return Math.min(Math.max(requested, 1), MAX_TOP_K);
    }

    private List<Product> loadPreservingOrder(List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, Product> byId = productRepository.findAllByIdIn(ids).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        List<Product> ordered = new ArrayList<>();
        for (Long id : ids) {
            Product product = byId.get(id);
            if (product != null) {
                ordered.add(product);
            }
        }
        return ordered;
    }

    private List<Product> popularFallback(int limit) {
        LinkedHashSet<Long> ids = new LinkedHashSet<>(productRepository.findProductIdsByPopularity(PageRequest.of(0, limit)));
        if (ids.size() < limit) {
            ids.addAll(productRepository.findNewestProductIds(PageRequest.of(0, limit)));
        }
        List<Long> limited = ids.stream().limit(limit).toList();
        return loadPreservingOrder(limited);
    }
}
