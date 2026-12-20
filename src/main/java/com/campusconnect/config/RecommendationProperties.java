package com.campusconnect.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "campusconnect.recommendations")
public record RecommendationProperties(
        String baseUrl,
        String path,
        int topK,
        int connectTimeoutMs,
        int readTimeoutMs,
        boolean fallbackEnabled
) {
}
