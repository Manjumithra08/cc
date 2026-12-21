package com.campusconnect.recommendation;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Response contract expected from the external Python FastAPI recommendation service.
 *
 * <pre>
 * GET {RECOMMENDATION_SERVICE_URL}/recommend/{studentId}?top_k=10
 * {
 *   "student_id": 1,
 *   "model_version": "svd-v1",
 *   "recommendations": [
 *     { "product_id": 12, "score": 0.93 },
 *     { "product_id": 7,  "score": 0.81 }
 *   ]
 * }
 * </pre>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MlRecommendationResponse(
        @JsonProperty("student_id") Integer studentId,
        @JsonProperty("model_version") String modelVersion,
        @JsonProperty("recommendations") List<MlRecommendationItem> recommendations
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record MlRecommendationItem(
            @JsonProperty("product_id") Integer productId,
            @JsonProperty("score") Double score
    ) {
    }
}
