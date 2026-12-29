package res.restaurante.restaurante.acceso;

import java.util.Set;
import java.util.List;

import org.springframework.http.HttpStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.acceso.entidad.Rol;
import res.restaurante.restaurante.acceso.entidad.Sucursal;
import res.restaurante.restaurante.acceso.entidad.Usuario;
import res.restaurante.restaurante.acceso.repositorio.RolRepository;
import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.acceso.repositorio.UsuarioRepository;
import res.restaurante.restaurante.acceso.repositorio.AccesoRepository;
import res.restaurante.restaurante.config.security.JwtUser;

@Service
@RequiredArgsConstructor
class SucursalService {
    private final UsuarioRepository usuarios;
    private final SucursalRepository sucursales;
    private final RolRepository roles;
    private final AccesoRepository datosAcceso;
    private final AuditoriaAccesoService auditoriaAccesoService;
    private final AutorizacionAdministrativaService autorizacionAdministrativaService;
    private final RolService rolService;

    void asignarSucursalOperativa(JwtUser actor, Long idUsuario, Long idSucursal) {
        autorizacionAdministrativaService.exigirEnSucursal(actor, idSucursal, "sucursales.administrar");
        autorizacionAdministrativaService.exigirGlobalSiUsuarioAdministrador(actor, idUsuario);
        usuarios.findById(idUsuario).filter(Usuario::isActivo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (datosAcceso.contarAsignacionSucursalActiva(idUsuario, idSucursal) != 1)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El usuario no tiene esa sucursal asignada");
        Long sucursalAnterior = datosAcceso.buscarSucursalOperativa(idUsuario).stream().findFirst().orElse(null);
        datosAcceso.quitarSucursalOperativa(idUsuario, actor.userId());
        datosAcceso.establecerSucursalOperativa(idUsuario, idSucursal, actor.userId());
        datosAcceso.incrementarVersion(idUsuario, actor.userId());
        datosAcceso.revocarSesionesUsuario(idUsuario, actor.userId());
        auditoriaAccesoService.evento(actor.userId(), idUsuario, idSucursal, "SUCURSAL_OPERATIVA_CAMBIADA",
                "{\"anterior\":" + sucursalAnterior + ",\"nueva\":" + idSucursal + "}");
    }

    List<Sucursal> listarSucursales(JwtUser actor) {
        autorizacionAdministrativaService.exigir(actor, "sucursales.administrar");
        if (!autorizacionAdministrativaService.administradorGlobal(actor)) return sucursales.findByIdSucursalAndActivaTrue(actor.branchId())
                .map(List::of).orElseGet(List::of);
        return sucursales.findAllByActivaTrueOrderByNombreAsc();
    }

    List<AccesoController.AsignacionSucursalVista> asignacionesDeUsuario(JwtUser actor, Long idUsuario) {
        autorizacionAdministrativaService.exigir(actor, "sucursales.administrar");
        usuarios.findById(idUsuario).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        List<Object[]> asignaciones = autorizacionAdministrativaService.administradorGlobal(actor) ? datosAcceso.asignacionesDeUsuario(idUsuario)
                : datosAcceso.asignacionesDeUsuarioEnSucursal(idUsuario, actor.branchId());
        return asignaciones.stream().map(fila ->
                new AccesoController.AsignacionSucursalVista(((Number) fila[0]).longValue(), (String) fila[1],
                        ((Number) fila[2]).longValue(), (String) fila[3], (Boolean) fila[4], (Boolean) fila[5])).toList();
    }

    void agregarSucursal(JwtUser actor, Long idUsuario, Long idSucursal, Long idRol) {
        rolService.exigirRolNoJefe(idRol);
        autorizacionAdministrativaService.exigirEnSucursal(actor, idSucursal, "sucursales.administrar");
        autorizacionAdministrativaService.exigirGlobalSiUsuarioAdministrador(actor, idUsuario);
        usuarios.findById(idUsuario).filter(Usuario::isActivo).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        Sucursal sucursal = sucursales.findById(idSucursal).filter(Sucursal::isActiva)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sucursal inexistente o inactiva"));
        Rol rol = roles.findById(idRol).filter(Rol::isActivo).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        autorizacionAdministrativaService.exigirGlobalParaAsignarAdministrador(actor, rol.getIdRol());
        if (datosAcceso.contarAsignacionSucursalActiva(idUsuario, idSucursal) > 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El usuario ya tiene asignada esa sucursal");
        datosAcceso.crearAsignacion(idUsuario, sucursal.getIdSucursal(), rol.getIdRol(), false, actor.userId());
        autorizacionAdministrativaService.invalidarAccesoUsuario(idUsuario, actor.userId());
        auditoriaAccesoService.evento(actor.userId(), idUsuario, idSucursal, "SUCURSAL_ASIGNADA", "{\"rolId\":" + idRol + "}");
    }

    void cambiarRolSucursal(JwtUser actor, Long idUsuario, Long idSucursal, Long idRol) {
        autorizacionAdministrativaService.exigirNoJefe(idUsuario);
        rolService.exigirRolNoJefe(idRol);
        autorizacionAdministrativaService.exigirEnSucursal(actor, idSucursal, "usuarios.administrar");
        autorizacionAdministrativaService.exigirGlobalSiUsuarioAdministrador(actor, idUsuario);
        datosAcceso.bloquearCambiosAdministradores();
        Rol nuevo = roles.findById(idRol).filter(Rol::isActivo).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        autorizacionAdministrativaService.exigirGlobalParaAsignarAdministrador(actor, nuevo.getIdRol());
        Object[] asignacionDetalle = datosAcceso.detalleAsignacion(idUsuario, idSucursal).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Asignación no encontrada"));
        Long asignacion = ((Number) asignacionDetalle[0]).longValue();
        Long rolAnterior = ((Number) asignacionDetalle[1]).longValue();
        Set<String> permisosAnteriores = Set.copyOf(datosAcceso.permisosEfectivos(idUsuario, idSucursal));
        boolean conservaAdminEnEstaSucursal = datosAcceso.permisosDelRol(idRol).contains("roles.administrar");
        if (permisosAnteriores.contains("roles.administrar") && !conservaAdminEnEstaSucursal
                && datosAcceso.contarAdministradoresExceptoAsignacion(asignacion) == 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No se puede quitar el último administrador activo");
        datosAcceso.cambiarRolAsignacion(idUsuario, idSucursal, nuevo.getIdRol(), actor.userId());
        autorizacionAdministrativaService.invalidarAccesoUsuario(idUsuario, actor.userId());
        auditoriaAccesoService.evento(actor.userId(), idUsuario, idSucursal, "ROL_SUCURSAL_CAMBIADO", "{\"rolAnterior\":" + rolAnterior
                + ",\"rolNuevo\":" + nuevo.getIdRol() + "}");
    }

    void quitarSucursal(JwtUser actor, Long idUsuario, Long idSucursal) {
        autorizacionAdministrativaService.exigirNoJefe(idUsuario);
        autorizacionAdministrativaService.exigirEnSucursal(actor, idSucursal, "sucursales.administrar");
        autorizacionAdministrativaService.exigirGlobalSiUsuarioAdministrador(actor, idUsuario);
        datosAcceso.bloquearCambiosAdministradores();
        Long asignacion = datosAcceso.buscarAsignacion(idUsuario, idSucursal).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Asignación no encontrada"));
        if (datosAcceso.permisosEfectivos(idUsuario, idSucursal).contains("roles.administrar")
                && datosAcceso.contarAdministradoresExceptoAsignacion(asignacion) == 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No se puede quitar la única asignación del último administrador activo");
        datosAcceso.revocarExcepcionesAsignacion(asignacion);
        datosAcceso.desactivarAsignacion(idUsuario, idSucursal, actor.userId());
        autorizacionAdministrativaService.invalidarAccesoUsuario(idUsuario, actor.userId());
        auditoriaAccesoService.evento(actor.userId(), idUsuario, idSucursal, "SUCURSAL_QUITADA", "{\"asignacionId\":" + asignacion + "}");
    }

    Sucursal crearSucursal(JwtUser actor, String nombre) {
        autorizacionAdministrativaService.exigir(actor, "roles.administrar");
        String limpio = nombre.trim();
        if (sucursales.existsByNombreIgnoreCase(limpio))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe una sucursal con ese nombre");
        Sucursal nueva = sucursales.save(new Sucursal(limpio));
        auditoriaAccesoService.evento(actor.userId(), null, nueva.getIdSucursal(), "SUCURSAL_CREADA", "{}");
        return nueva;
    }
}
