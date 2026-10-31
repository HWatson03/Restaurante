package res.restaurante.restaurante.config.security;

import java.security.Principal;

/** Identidad mínima extraída de un JWT válido. */
public record JwtUser(Long userId, String subject, String role) implements Principal {
    @Override
    public String getName() {
        return subject;
    }
}
