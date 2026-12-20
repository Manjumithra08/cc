package com.campusconnect.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "campusconnect.cors")
public record CorsProperties(List<String> allowedOrigins) {
}
