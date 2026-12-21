package com.campusconnect.dto;

import java.util.List;

/**
 * Recommendation payload.
 *
 * @param source "fastapi-ml" when produced by the Python FastAPI ML service,
 *               "popular-fallback" when the service was unavailable and the local fallback was used.
 */
public record RecommendationResponse(
        Integer studentId,
        String source,
        List<ProductResponse> products,
        String message
) {
}
