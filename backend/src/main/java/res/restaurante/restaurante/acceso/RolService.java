package res.restaurante.restaurante.acceso;

import java.util.Set;
import java.util.List;

import org.springframework.http.HttpStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.acceso.entidad.Rol;
import res.restaurante.restaurante.acceso.repositorio.RolRepository;
import res.restaurante.restaurante.acceso.repositorio.UsuarioRepository;
import res.restaurante.restaurante.acceso.repositorio.AccesoRepository;
import res.restaurante.restaurante.config.security.JwtUser;

@Service
@RequiredArgsConstructor
class RolService {
    private final UsuarioRepository usuarios;
    private final RolRepository roles;
    private final AccesoRepository datosAcceso;
    private final AccesoService acceso;
    private final AuditoriaAccesoService auditoriaAccesoService;
    private final AutorizacionAdministrativaService autorizacionAdministrativaService;

    /** Reglas del jefe del sistema: el rol y su asignación son irrevocables (también lo impone la migración V13). */
    void exigirRolNoJefe(Long idRol) {
        if (datosAcceso.esRolJefe(idRol))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El rol jefe del sistema es irrevocable y no se asigna ni se modifica");
    }

    static void exigirSinPermisoSuplantar(Set<String> codigos) {
        if (codigos.contains("usuarios.suplantar"))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El permiso usuarios.suplantar es exclusivo del jefe del sistema");
    }

    Rol crearRol(JwtUser actor, String nombre, String descripcion, Set<String> codigos) {
        autorizacionAdministrativaService.exigir(actor, "roles.administrar");
        exigirSinPermisoSuplantar(codigos);
        String nombreLimpio = nombre.trim();
        if (roles.existsByNombreIgnoreCase(nombreLimpio))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un rol con el nombre «" + nombreLimpio + "»");
        Set<String> catalogo = acceso.catalogoPermisos();
        if (!catalogo.containsAll(codigos))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El rol contiene permisos desconocidos");
        Rol rol = roles.saveAndFlush(new Rol(nombreLimpio, descripcion));
        codigos.forEach(codigo -> datosAcceso.agregarPermisoRol(rol.getIdRol(), codigo));
        auditoriaAccesoService.evento(actor.userId(), null, null, "ROL_CREADO", "{\"rolId\":" + rol.getIdRol() + "}");
        return rol;
    }

    void reemplazarPermisosRol(JwtUser actor, Long idRol, Set<String> codigos) {
        autorizacionAdministrativaService.exigir(actor, "roles.administrar");
        exigirRolNoJefe(idRol);
        exigirSinPermisoSuplantar(codigos);
        Rol rol = roles.findById(idRol).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!acceso.catalogoPermisos().containsAll(codigos))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Permiso desconocido");
        datosAcceso.bloquearCambiosAdministradores();
        List<String> anteriores = datosAcceso.permisosDelRol(idRol);
        if (anteriores.contains("roles.administrar") && !codigos.contains("roles.administrar")
                && datosAcceso.contarAdministradoresEnRol(idRol) > 0 && datosAcceso.contarAdministradoresFueraDeRol(idRol) == 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No se puede quitar el último administrador activo");
        datosAcceso.borrarPermisosRol(idRol);
        codigos.forEach(codigo -> datosAcceso.agregarPermisoRol(idRol, codigo));
        revocarSesionesRol(idRol, actor.userId());
        auditoriaAccesoService.evento(actor.userId(), null, null, "PERMISOS_ROL_CAMBIADOS", "{\"rolId\":" + rol.getIdRol()
                + ",\"anteriores\":" + AuditoriaAccesoService.jsonArray(anteriores) + ",\"nuevos\":" + AuditoriaAccesoService.jsonArray(codigos) + "}");
    }

    List<Rol> listarRoles(JwtUser actor) {
        autorizacionAdministrativaService.exigir(actor, "roles.administrar");
        return roles.findAllByActivoTrueOrderByNombreAsc();
    }

    List<String> permisosRol(Long idRol) {
        return datosAcceso.permisosDelRol(idRol);
    }

    void editarRol(JwtUser actor, Long idRol, String nombre, String descripcion) {
        autorizacionAdministrativaService.exigir(actor, "roles.administrar");
        exigirRolNoJefe(idRol);
        Rol rol = roles.findById(idRol).filter(Rol::isActivo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        String nombreLimpio = nombre.trim();
        if (roles.existsByNombreIgnoreCaseAndIdRolNot(nombreLimpio, idRol))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un rol con el nombre «" + nombreLimpio + "»");
        String nombreAnterior = rol.getNombre();
        String descripcionAnterior = rol.getDescripcion();
        rol.actualizar(nombreLimpio, descripcion == null || descripcion.isBlank() ? null : descripcion.trim());
        roles.save(rol);
        auditoriaAccesoService.evento(actor.userId(), null, null, "ROL_EDITADO", "{\"rolId\":" + idRol
                + ",\"nombreAnterior\":" + AuditoriaAccesoService.jsonString(nombreAnterior) + ",\"nombreNuevo\":" + AuditoriaAccesoService.jsonString(rol.getNombre())
                + ",\"descripcionAnterior\":" + AuditoriaAccesoService.jsonNullable(descripcionAnterior) + ",\"descripcionNueva\":"
                + AuditoriaAccesoService.jsonNullable(rol.getDescripcion()) + "}");
    }

    void desactivarRol(JwtUser actor, Long idRol) {
        autorizacionAdministrativaService.exigir(actor, "roles.administrar");
        exigirRolNoJefe(idRol);
        datosAcceso.bloquearCambiosAdministradores();
        Rol rol = roles.findById(idRol).filter(Rol::isActivo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (rol.isProtegido()) throw new ResponseStatusException(HttpStatus.CONFLICT, "El rol está protegido");
        if (datosAcceso.contarAdministradoresEnRol(idRol) > 0 && datosAcceso.contarAdministradoresFueraDeRol(idRol) == 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No se puede desactivar el rol del último administrador activo");
        rol.setActivo(false);
        roles.save(rol);
        revocarSesionesRol(idRol, actor.userId());
        auditoriaAccesoService.evento(actor.userId(), null, null, "ROL_DESACTIVADO", "{\"rolId\":" + idRol + "}");
    }

    void revocarSesionesRol(Long idRol, Long actor) {
        datosAcceso.incrementarVersionUsuariosRol(idRol, actor);
        datosAcceso.revocarSesionesRol(idRol, actor);
    }
}
