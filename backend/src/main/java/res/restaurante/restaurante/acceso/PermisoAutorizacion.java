package res.restaurante.restaurante.acceso;

import java.util.List;
import java.util.Set;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.config.security.JwtUser;

/**
 * Evaluador de permisos efectivos para anotaciones {@code @PreAuthorize} en cada endpoint.
 * Consulta los permisos vigentes en PostgreSQL en cada petición para que cualquier
 * revocación surta efecto inmediato.
 */
@Component("permisoAutorizacion")
public class PermisoAutorizacion {
    private static final String ADMIN_GLOBAL = "roles.administrar";

    private final AccesoService acceso;
    private final SucursalRepository sucursales;

    public PermisoAutorizacion(AccesoService acceso, SucursalRepository sucursales) {
        this.acceso = acceso;
        this.sucursales = sucursales;
    }

    private JwtUser usuarioActual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof JwtUser user)) {
            return null;
        }
        return user;
    }

    private boolean esAdminGlobal(JwtUser user) {
        return acceso.permisos(user.userId(), user.branchId()).contains(ADMIN_GLOBAL);
    }

    private boolean sucursalActiva(Long idSucursal) {
        return idSucursal != null
                && idSucursal > 0
                && sucursales.findByIdSucursalAndActivaTrue(idSucursal).isPresent();
    }

    /** Verifica un permiso exacto en la sucursal de la sesión actual. */
    public boolean tiene(String codigo) {
        JwtUser user = usuarioActual();
        if (user == null) return false;
        return acceso.permisos(user.userId(), user.branchId()).contains(codigo);
    }

    /** Verifica un permiso en la sucursal actual o rol de administrador global. */
    public boolean tieneOGlobal(String codigo) {
        JwtUser user = usuarioActual();
        if (user == null) return false;
        Set<String> permisos = acceso.permisos(user.userId(), user.branchId());
        return permisos.contains(ADMIN_GLOBAL) || permisos.contains(codigo);
    }

    /**
     * Verifica un permiso en una sucursal concreta. Si la sucursal no es válida o no
     * existe/está inactiva, deja pasar al servicio para responder 400/404 sin filtrar existencia.
     */
    public boolean tieneEn(Long idSucursal, String codigo) {
        JwtUser user = usuarioActual();
        if (user == null) return false;
        if (!sucursalActiva(idSucursal)) return true;
        return acceso.permisos(user.userId(), idSucursal).contains(codigo);
    }

    /** Verifica al menos uno de los permisos indicados en la sucursal concreta. */
    public boolean tieneAlgunoEn(Long idSucursal, String... codigos) {
        JwtUser user = usuarioActual();
        if (user == null) return false;
        if (!sucursalActiva(idSucursal)) return true;
        Set<String> permisos = acceso.permisos(user.userId(), idSucursal);
        for (String codigo : codigos) {
            if (permisos.contains(codigo)) return true;
        }
        return false;
    }

    /** Verifica un permiso en la sucursal concreta o administrador global. */
    public boolean tieneEnOGlobal(Long idSucursal, String codigo) {
        JwtUser user = usuarioActual();
        if (user == null) return false;
        if (!sucursalActiva(idSucursal)) return true;
        return esAdminGlobal(user) || acceso.permisos(user.userId(), idSucursal).contains(codigo);
    }

    /** Verifica al menos uno de los permisos indicados en la sucursal concreta o administrador global. */
    public boolean tieneAlgunoEnOGlobal(Long idSucursal, String... codigos) {
        JwtUser user = usuarioActual();
        if (user == null) return false;
        if (!sucursalActiva(idSucursal)) return true;
        if (esAdminGlobal(user)) return true;
        Set<String> permisos = acceso.permisos(user.userId(), idSucursal);
        for (String codigo : codigos) {
            if (permisos.contains(codigo)) return true;
        }
        return false;
    }

    /** Verifica el permiso exacto correspondiente a cada acción de CocinaController. */
    public boolean tieneAccionCocina(Long idSucursal, String accion) {
        if (accion == null) return true;
        String permiso = switch (accion) {
            case "plantilla", "composicion" -> "cocina.configurar";
            case "despiece", "tanda", "lista", "clasificar" -> "cocina.preparar";
            case "conteo", "ingreso" -> "cocina.conciliar";
            case "reserva", "cancelar", "entregar" -> "cocina.despachar";
            default -> null;
        };
        if (permiso == null) return true;
        return tieneEn(idSucursal, permiso);
    }

    /** Verifica el permiso en todas las sucursales solicitadas (reportes consolidados). */
    public boolean tieneEnSucursales(List<Long> idSucursales, String codigo) {
        JwtUser user = usuarioActual();
        if (user == null) return false;
        if (idSucursales == null || idSucursales.isEmpty()) return true;
        for (Long idSucursal : idSucursales) {
            if (!tieneEn(idSucursal, codigo)) return false;
        }
        return true;
    }
}
