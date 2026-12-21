package com.campusconnect.recommendation;

import com.campusconnect.config.RecommendationProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;
import java.util.Optional;

/**
 * HTTP client for the separate Python FastAPI machine-learning recommendation service.
 *
 * <p>Calls {@code GET {baseUrl}{path}?top_k=N} where the path defaults to
 * {@code /recommend/{studentId}}. Any network error, timeout or non-2xx response is returned as
 * an empty result so the caller can fall back gracefully.</p>
 */
@Component
public class RecommendationClient {

    private static final Logger log = LoggerFactory.getLogger(RecommendationClient.class);

    private final RestClient restClient;
    private final RecommendationProperties properties;

    public RecommendationClient(RestClient.Builder builder, RecommendationProperties properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(Math.max(1, properties.connectTimeoutMs())));
        requestFactory.setReadTimeout(Duration.ofMillis(Math.max(1, properties.readTimeoutMs())));

        this.restClient = builder
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .build();
        this.properties = properties;
    }

    public Optional<MlRecommendationResponse> fetchRecommendations(Integer studentId, int topK) {
        String path = properties.path().replace("{studentId}", String.valueOf(studentId));
        String uri = UriComponentsBuilder.fromPath(path)
                .queryParam("top_k", topK)
                .build()
                .encode()
                .toUriString();
        try {
            MlRecommendationResponse response = restClient.get()
                    .uri(uri)
                    .retrieve()
                    .body(MlRecommendationResponse.class);
            return Optional.ofNullable(response);
        } catch (RestClientException ex) {
            log.warn("Recommendation service at {}{} unavailable: {}", properties.baseUrl(), uri, ex.getMessage());
            return Optional.empty();
        }
    }
}
