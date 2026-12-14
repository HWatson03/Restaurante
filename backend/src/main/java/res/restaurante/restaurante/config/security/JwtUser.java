package res.restaurante.restaurante.config.security;

import java.security.Principal;

/**
 * Identidad mínima extraída de un JWT válido.
 * {@code actorId} es el jefe del sistema cuando la sesión es una suplantación; si no, es null.
 */
public record JwtUser(Long userId, String subject, String role, String sessionId,
                      Long branchId, long securityVersion, Long actorId) implements Principal {
    public JwtUser(Long userId, String subject, String role) {
        this(userId, subject, role, null, null, 0L, null);
    }
    public JwtUser(Long userId, String subject, String role, String sessionId, Long branchId, long securityVersion) {
        this(userId, subject, role, sessionId, branchId, securityVersion, null);
    }
    /** Verdadero si alguien distinto del titular de la cuenta está usando esta sesión. */
    public boolean suplantado() {
        return actorId != null;
    }
    @Override
    public String getName() {
        return subject;
    }
}
