package res.restaurante.restaurante.acceso;

import java.util.Set;
import java.util.List;

import org.springframework.http.HttpStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.acceso.entidad.Usuario;
import res.restaurante.restaurante.acceso.repositorio.RolRepository;
import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.acceso.repositorio.UsuarioRepository;
import res.restaurante.restaurante.acceso.repositorio.AccesoRepository;
import res.restaurante.restaurante.config.security.JwtUser;

@Service
@RequiredArgsConstructor
class AutorizacionAdministrativaService {
    private final UsuarioRepository usuarios;
    private final SucursalRepository sucursales;
    private final RolRepository roles;
    private final AccesoRepository datosAcceso;
    private final AccesoService acceso;

    private static final Set<String> PERMISOS_ADMINISTRACION_GLOBAL = Set.of(
            "usuarios.consultar", "usuarios.administrar", "roles.administrar",
            "permisos.asignar", "sucursales.administrar");

    void exigirNoJefe(Long idUsuario) {
        if (datosAcceso.esJefeSistema(idUsuario))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La cuenta del jefe del sistema no se puede modificar");
    }

    void invalidarAccesoUsuario(Long idUsuario, Long actor) {
        datosAcceso.incrementarVersion(idUsuario, actor);
        datosAcceso.revocarSesionesUsuario(idUsuario, actor);
    }

    void exigir(JwtUser actor, String permiso) {
        if (PERMISOS_ADMINISTRACION_GLOBAL.contains(permiso) && administradorGlobal(actor)) return;
        if (!acceso.permisos(actor.userId(), actor.branchId()).contains(permiso))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Permiso insuficiente");
    }

    void exigirEnSucursal(JwtUser actor, Long idSucursal, String permiso) {
        if (administradorGlobal(actor)) return;
        if (idSucursal == null || !acceso.permisos(actor.userId(), idSucursal).contains(permiso))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Permiso insuficiente en la sucursal indicada");
    }

    void exigirEnTodasLasSucursales(JwtUser actor, Long idUsuario, String permiso) {
        if (administradorGlobal(actor)) return;
        exigir(actor, permiso);
        List<Long> asignadas = datosAcceso.sucursalesActivasDeUsuario(idUsuario);
        if (asignadas.isEmpty())
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario sin sucursales activas asignadas");
        if (asignadas.stream().anyMatch(idSucursal -> !acceso.permisos(actor.userId(), idSucursal).contains(permiso)))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Se requiere permiso en todas las sucursales asignadas al usuario");
    }

    boolean administradorGlobal(JwtUser actor) {
        return acceso.permisos(actor.userId(), actor.branchId()).contains("roles.administrar");
    }

    void exigirGlobalParaAsignarAdministrador(JwtUser actor, Long idRol) {
        if (datosAcceso.permisosDelRol(idRol).contains("roles.administrar") && !administradorGlobal(actor))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo un administrador global puede asignar el rol de administración global");
    }

    void exigirGlobalSiUsuarioAdministrador(JwtUser actor, Long idUsuario) {
        if (datosAcceso.esAdministradorEfectivo(idUsuario) && !administradorGlobal(actor))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo un administrador global puede modificar la asignación de otro administrador global");
    }
}
