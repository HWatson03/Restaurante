package res.restaurante.restaurante.config.security;

import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

/** Acceso tipado a la identidad de seguridad para auditoría y servicios. */
public final class CurrentUser {
    private CurrentUser() { }

    public static Optional<JwtUser> get() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof JwtUser user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    /** Identidad del JWT actual desde SecurityContextHolder; responde 401 si no hay sesión. */
    public static JwtUser actual() {
        return get().orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    /** Identidad del JWT de la petición; responde 401 si no hay una autenticada. */
    public static JwtUser requerir(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof JwtUser user))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return user;
    }
}
