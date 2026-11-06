package res.restaurante.restaurante.acceso;

import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import res.restaurante.restaurante.acceso.repositorio.AccesoRepository;
import res.restaurante.restaurante.config.security.JwtUser;

/** Resuelve asignación y permisos vigentes consultando la fuente persistente en cada petición. */
@Service
public class AccesoService {
    private final AccesoRepository repositorio;

    public AccesoService(AccesoRepository repositorio) { this.repositorio = repositorio; }

    @Transactional(readOnly = true)
    public boolean identidadVigente(JwtUser user) {
        if (user.sessionId() == null) return false;
        try { return repositorio.sesionVigente(user.userId(), java.util.UUID.fromString(user.sessionId()), user.securityVersion()); }
        catch (IllegalArgumentException e) { return false; }
    }

    @Transactional
    public boolean autenticarYRegistrarActividad(JwtUser user) {
        if (user.sessionId() == null) return false;
        try { return repositorio.marcarActividad(java.util.UUID.fromString(user.sessionId()), user.userId(), user.securityVersion()) == 1; }
        catch (IllegalArgumentException e) { return false; }
    }

    @Transactional(readOnly = true)
    public Set<Long> sucursalesAsignadas(Long userId) {
        return Set.copyOf(repositorio.sucursalesOperativas(userId));
    }

    @Transactional(readOnly = true)
    public Set<String> permisos(Long userId, Long branchId) {
        if (branchId == null) return Set.of();
        return Set.copyOf(repositorio.permisosEfectivos(userId, branchId));
    }

    @Transactional(readOnly = true)
    public boolean usuarioAsignadoActivo(Long userId, Long branchId) {
        return repositorio.usuarioAsignadoActivo(userId, branchId);
    }

    @Transactional(readOnly = true)
    public Set<String> catalogoPermisos() {
        return Set.copyOf(repositorio.catalogoPermisos());
    }
}
