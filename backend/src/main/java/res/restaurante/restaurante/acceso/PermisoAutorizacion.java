package res.restaurante.restaurante.acceso;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import res.restaurante.restaurante.config.security.JwtUser;

/**
 * Usar en anotaciones @PreAuthorize("@permisoAutorizacion.tiene('ventas.cobrar')").
 */
@Component("permisoAutorizacion")
public class PermisoAutorizacion {
    private final AccesoService acceso;

    public PermisoAutorizacion(AccesoService acceso) {
        this.acceso = acceso;
    }

    public boolean tiene(String codigo) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof JwtUser user)) return false;
        return acceso.permisos(user.userId(), user.branchId()).contains(codigo);
    }
}
