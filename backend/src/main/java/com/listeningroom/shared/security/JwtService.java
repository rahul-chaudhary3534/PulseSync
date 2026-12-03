package com.listeningroom.shared.security;

import com.listeningroom.shared.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);
    private final SecretKey secretKey;
    private final long expirationMs;

    public JwtService(AppProperties appProperties) {
        String configuredSecret = appProperties.getJwt().getSecret();
        byte[] keyBytes;
        if (configuredSecret == null || configuredSecret.isBlank() || configuredSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            log.warn("JWT_SECRET is not configured or shorter than 32 bytes; generating ephemeral runtime key for this instance.");
            keyBytes = new byte[32];
            new SecureRandom().nextBytes(keyBytes);
        } else {
            keyBytes = configuredSecret.getBytes(StandardCharsets.UTF_8);
        }
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        this.expirationMs = appProperties.getJwt().getExpirationMs();
    }

    public String generateToken(AuthenticatedUser user) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);
        return Jwts.builder()
                .subject(user.userId().toString())
                .claim("displayName", user.displayName())
                .claim("admin", user.admin())
                .issuedAt(now)
                .expiration(expiry)
                .signWith(secretKey)
                .compact();
    }

    public AuthenticatedUser parseToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        UUID userId = UUID.fromString(claims.getSubject());
        String displayName = claims.get("displayName", String.class);
        Boolean admin = claims.get("admin", Boolean.class);
        return new AuthenticatedUser(userId, displayName != null ? displayName : "Listener", Boolean.TRUE.equals(admin));
    }
}
