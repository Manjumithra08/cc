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
 * Issues and parses HS256 JWTs.
 *
 * <p>Token subject = student college_email (the login and lookup identifier). The role claim is
 * informational only; authorization always re-derives the role from ADMIN_COLLEGE_EMAILS.</p>
 */
@Service
public class JwtService {

    private static final String STUDENT_ID_CLAIM = "studentId";
    private static final String ROLE_CLAIM = "role";

    private final SecretKey key;
    private final JwtProperties properties;

    public JwtService(JwtProperties properties) {
        this.properties = properties;
        if (properties.secret() == null || properties.secret().getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 bytes long");
        }
        this.key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(Student student, Role role) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(properties.expirationMinutes(), ChronoUnit.MINUTES);
        return Jwts.builder()
                .subject(student.getCollegeEmail())
                .claim(STUDENT_ID_CLAIM, student.getId())
                .claim(ROLE_CLAIM, role.name())
                .issuer(properties.issuer())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(key)
                .compact();
    }

    public Optional<TokenPayload> parseToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            String collegeEmail = claims.getSubject();
            if (collegeEmail == null || collegeEmail.isBlank()) {
                return Optional.empty();
            }
            Object idClaim = claims.get(STUDENT_ID_CLAIM);
            Integer studentId = idClaim instanceof Number number ? number.intValue() : null;
            String role = claims.get(ROLE_CLAIM, String.class);
            return Optional.of(new TokenPayload(collegeEmail, studentId, role));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public record TokenPayload(String collegeEmail, Integer studentId, String role) {
    }
}
