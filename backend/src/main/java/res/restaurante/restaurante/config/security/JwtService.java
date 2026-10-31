package res.restaurante.restaurante.config.security;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

/** Genera y valida tokens firmados. No conoce entidades ni reglas de inicio de sesión. */
@Service
public class JwtService {
    private final SecretKey key;
    private final long accessExpirationMs;
    private final long refreshExpirationMs;

    public JwtService(@Value("${security.jwt.secret}") String secret,
                      @Value("${security.jwt.access-token-expiration:900000}") long accessExpirationMs,
                      @Value("${security.jwt.refresh-token-expiration:604800000}") long refreshExpirationMs) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET debe contener al menos 32 bytes aleatorios");
        }
        if (accessExpirationMs <= 0 || refreshExpirationMs <= 0) {
            throw new IllegalStateException("Las expiraciones JWT deben ser positivas");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessExpirationMs = accessExpirationMs;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    public String createAccessToken(Long userId, String subject, String role) {
        return createToken(userId, subject, role, "access", accessExpirationMs);
    }

    public String createRefreshToken(Long userId, String subject, String role) {
        return createToken(userId, subject, role, "refresh", refreshExpirationMs);
    }

    private String createToken(Long userId, String subject, String role, String type, long lifetimeMs) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(subject)
                .claim("uid", userId)
                .claim("role", role)
                .claim("type", type)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(lifetimeMs)))
                .signWith(key)
                .compact();
    }

    public JwtUser parseAccessToken(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        if (!"access".equals(claims.get("type", String.class))) {
            throw new JwtException("El token no es de acceso");
        }
        Object rawId = claims.get("uid");
        Long userId = rawId instanceof Number number ? number.longValue() : null;
        String role = claims.get("role", String.class);
        if (userId == null || role == null || role.isBlank()) {
            throw new JwtException("El token no contiene identidad y rol válidos");
        }
        return new JwtUser(userId, claims.getSubject(), role);
    }
}
