package res.restaurante.restaurante.config.security;

import java.security.Principal;

/** Identidad mínima extraída de un JWT válido. */
public record JwtUser(Long userId, String subject, String role, String sessionId,
                      Long branchId, long securityVersion) implements Principal {
    public JwtUser(Long userId, String subject, String role) {
        this(userId, subject, role, null, null, 0L);
    }
    @Override
    public String getName() {
        return subject;
    }
}
