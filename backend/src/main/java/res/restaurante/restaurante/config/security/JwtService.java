package res.restaurante.restaurante.config.security;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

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
        return createAccessToken(userId, subject, role, UUID.randomUUID(), null, 0L);
    }

    public String createAccessToken(Long userId, String subject, String role, UUID sessionId,
                                    Long branchId, long securityVersion) {
        return createAccessToken(userId, subject, role, sessionId, branchId, securityVersion, null);
    }

    /** Token de acceso; {@code actorId} no nulo marca una suplantación (claim {@code act}). */
    public String createAccessToken(Long userId, String subject, String role, UUID sessionId,
                                    Long branchId, long securityVersion, Long actorId) {
        return createToken(userId, subject, role, "access", accessExpirationMs, sessionId, branchId, securityVersion, actorId);
    }

    public String createRefreshToken(Long userId, String subject, String role) {
        return createRefreshToken(userId, subject, role, UUID.randomUUID());
    }

    public String createRefreshToken(Long userId, String subject, String role, UUID sessionId) {
        return createToken(userId, subject, role, "refresh", refreshExpirationMs, sessionId, null, 0L, null);
    }

    public String createRefreshToken(Long userId, String subject, String role, UUID sessionId,
                                     Long branchId, long securityVersion) {
        return createRefreshToken(userId, subject, role, sessionId, branchId, securityVersion, null);
    }

    public String createRefreshToken(Long userId, String subject, String role, UUID sessionId,
                                     Long branchId, long securityVersion, Long actorId) {
        return createToken(userId, subject, role, "refresh", refreshExpirationMs, sessionId, branchId, securityVersion, actorId);
    }

    public JwtUser parseRefreshToken(String token) {
        return parseToken(token, "refresh");
    }

    public long accessExpirationMs() { return accessExpirationMs; }
    public long refreshExpirationMs() { return refreshExpirationMs; }

    private String createToken(Long userId, String subject, String role, String type, long lifetimeMs,
                               UUID sessionId, Long branchId, long securityVersion, Long actorId) {
        Instant now = Instant.now();
        var builder = Jwts.builder()
                .subject(subject)
                .claim("uid", userId)
                .claim("role", role)
                .claim("sid", sessionId.toString())
                .claim("bid", branchId)
                .claim("sv", securityVersion)
                .claim("type", type);
        if (actorId != null) builder.claim("act", actorId);
        return builder
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(lifetimeMs)))
                .signWith(key)
                .compact();
    }

    public JwtUser parseAccessToken(String token) {
        return parseToken(token, "access");
    }

    private JwtUser parseToken(String token, String expectedType) {
        Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        if (!expectedType.equals(claims.get("type", String.class))) throw new JwtException("Tipo de token inválido");
        Object rawId = claims.get("uid");
        Long userId = rawId instanceof Number number ? number.longValue() : null;
        String role = claims.get("role", String.class);
        String rawSessionId = claims.get("sid", String.class);
        Number rawVersion = claims.get("sv", Number.class);
        if (userId == null || role == null || role.isBlank() || rawSessionId == null || rawVersion == null) {
            throw new JwtException("El token no contiene identidad y rol válidos");
        }
        UUID sessionId;
        try { sessionId = UUID.fromString(rawSessionId); }
        catch (IllegalArgumentException ex) { throw new JwtException("Sesión inválida", ex); }
        Object rawBranchId = claims.get("bid");
        Long branchId = rawBranchId instanceof Number number ? number.longValue() : null;
        Long actorId = claims.get("act") instanceof Number number ? number.longValue() : null;
        return new JwtUser(userId, claims.getSubject(), role, sessionId.toString(), branchId, rawVersion.longValue(), actorId);
    }
}
