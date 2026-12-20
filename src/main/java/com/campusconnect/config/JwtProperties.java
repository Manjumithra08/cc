package com.campusconnect.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "campusconnect.jwt")
public record JwtProperties(String secret, long expirationMinutes, String issuer) {
}
