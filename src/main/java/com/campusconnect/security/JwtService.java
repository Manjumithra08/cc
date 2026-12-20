package com.campusconnect.security;

import com.campusconnect.config.JwtProperties;
import com.campusconnect.domain.Role;
import com.campusconnect.domain.Student;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Optional;

/**
 * Creates and verifies HS256 JWT access tokens.
 * Token subject = student email (the login identifier).
 */
@Service
public class JwtService {

    private static final String ROLE_CLAIM = "role";
    private static final String STUDENT_ID_CLAIM = "studentId";
    private static final int MIN_SECRET_BYTES = 32;

    private final JwtProperties properties;
    private final SecretKey key;

    public JwtService(JwtProperties properties) {
        this.properties = properties;
        String secret = properties.secret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "campusconnect.jwt.secret must be at least 32 bytes for HS256. Set the JWT_SECRET environment variable.");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(Student student) {
        Instant now = Instant.now();
        Instant expiry = now.plus(properties.expirationMinutes(), ChronoUnit.MINUTES);
        return Jwts.builder()
                .subject(student.getEmail())
                .issuer(properties.issuer())
                .claim(STUDENT_ID_CLAIM, student.getId())
                .claim(ROLE_CLAIM, (student.getRole() == null ? Role.STUDENT : student.getRole()).name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(key)
                .compact();
    }

    public long expiresInMinutes() {
        return properties.expirationMinutes();
    }

    /**
     * Parses and verifies a token. Returns empty when the token is malformed, expired or has an invalid signature.
     */
    public Optional<TokenPayload> parse(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .requireIssuer(properties.issuer())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            String email = claims.getSubject();
            if (email == null || email.isBlank()) {
                return Optional.empty();
            }
            Long studentId = claims.get(STUDENT_ID_CLAIM, Number.class) == null
                    ? null
                    : claims.get(STUDENT_ID_CLAIM, Number.class).longValue();
            String role = claims.get(ROLE_CLAIM, String.class);
            return Optional.of(new TokenPayload(email, studentId, role));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public record TokenPayload(String email, Long studentId, String role) {
    }
}
