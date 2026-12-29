package res.restaurante.restaurante.acceso;

import java.util.Set;
import java.util.List;

import org.springframework.data.domain.Page;

import org.springframework.http.HttpStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.acceso.entidad.Rol;
import res.restaurante.restaurante.acceso.entidad.Sucursal;
import res.restaurante.restaurante.acceso.entidad.Usuario;
import res.restaurante.restaurante.acceso.repositorio.RolRepository;
import res.restaurante.restaurante.acceso.repositorio.UsuarioRepository;
import res.restaurante.restaurante.acceso.repositorio.AccesoRepository;
import res.restaurante.restaurante.config.security.JwtUser;

@Service
@RequiredArgsConstructor
public class AdministracionAccesoService {
    private final UsuarioRepository usuarios;
    private final RolRepository roles;
    private final AccesoRepository datosAcceso;
    private final AccesoService acceso;
    private final AuditoriaAccesoService auditoriaAccesoService;
    private final AutorizacionAdministrativaService autorizacionAdministrativaService;
    private final RolService rolService;
    private final SucursalService sucursalService;
    private final UsuarioService usuarioService;

    @Transactional
    public Usuario crearUsuario(JwtUser actor, String nombreUsuario, Long idPersona, PersonaDatos datosPersona,
                                String passwordTemporal,
                                Long idSucursal, Long idRol) {
        return usuarioService.crearUsuario(actor, nombreUsuario, idPersona, datosPersona, passwordTemporal, idSucursal, idRol);
    }

    @Transactional
    public Rol crearRol(JwtUser actor, String nombre, String descripcion, Set<String> codigos) {
        return rolService.crearRol(actor, nombre, descripcion, codigos);
    }

    @Transactional
    public void reemplazarPermisosRol(JwtUser actor, Long idRol, Set<String> codigos) {
        rolService.reemplazarPermisosRol(actor, idRol, codigos);
    }

    @Transactional
    public void cambiarExcepcion(JwtUser actor, Long idUsuario, Long idSucursal, String permiso, String efecto) {
        autorizacionAdministrativaService.exigirEnSucursal(actor, idSucursal, "permisos.asignar");
        if (!Set.of("PERMITIR", "DENEGAR", "HEREDAR").contains(efecto))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Efecto inválido");
        if (!acceso.catalogoPermisos().contains(permiso))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Permiso desconocido");
        if ("roles.administrar".equals(permiso) && !autorizacionAdministrativaService.administradorGlobal(actor))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo un administrador global puede cambiar el permiso de administración global");
        Long assignment = datosAcceso.buscarAsignacion(idUsuario, idSucursal).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Asignación no encontrada"));
        if ("roles.administrar".equals(permiso) && "DENEGAR".equals(efecto))
            datosAcceso.bloquearCambiosAdministradores();
        if ("roles.administrar".equals(permiso) && "DENEGAR".equals(efecto)
                && datosAcceso.esAdministradorEfectivo(idUsuario) && datosAcceso.contarAdministradoresExceptoAsignacion(assignment) == 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No se puede quitar el último administrador activo");
        datosAcceso.revocarExcepcion(assignment, permiso);
        if (!"HEREDAR".equals(efecto)) datosAcceso.crearExcepcion(assignment, permiso, efecto, actor.userId());
        datosAcceso.incrementarVersion(idUsuario, actor.userId());
        datosAcceso.revocarSesionesUsuario(idUsuario, actor.userId());
        auditoriaAccesoService.evento(actor.userId(), idUsuario, idSucursal, "EXCEPCION_PERMISO_CAMBIADA", "{\"permiso\":\"" + permiso + "\",\"efecto\":\"" + efecto + "\"}");
    }

    @Transactional
    public void asignarSucursalOperativa(JwtUser actor, Long idUsuario, Long idSucursal) {
        sucursalService.asignarSucursalOperativa(actor, idUsuario, idSucursal);
    }

    @Transactional(readOnly = true)
    public Page<Usuario> listarUsuarios(JwtUser actor, int pagina, int tamano, boolean activo) {
        return usuarioService.listarUsuarios(actor, pagina, tamano, activo);
    }

    @Transactional(readOnly = true)
    public List<Rol> listarRoles(JwtUser actor) {
        return rolService.listarRoles(actor);
    }

    @Transactional(readOnly = true)
    public List<Sucursal> listarSucursales(JwtUser actor) {
        return sucursalService.listarSucursales(actor);
    }

    @Transactional(readOnly = true)
    public List<AccesoController.AsignacionSucursalVista> asignacionesDeUsuario(JwtUser actor, Long idUsuario) {
        return sucursalService.asignacionesDeUsuario(actor, idUsuario);
    }

    @Transactional(readOnly = true)
    public List<String> permisosRol(Long idRol) {
        return rolService.permisosRol(idRol);
    }

    @Transactional(readOnly = true)
    public List<AccesoController.PermisoVista> catalogoPermisos(JwtUser actor) {
        autorizacionAdministrativaService.exigir(actor, "roles.administrar");
        return datosAcceso.catalogoPermisosCompleto().stream().map(fila -> new AccesoController.PermisoVista(
                (String) fila[0], (String) fila[1], (String) fila[2], (String) fila[3])).toList();
    }

    @Transactional(readOnly = true)
    public AccesoController.DetallePermisosUsuario detallePermisosUsuario(JwtUser actor, Long idUsuario, Long idSucursal) {
        autorizacionAdministrativaService.exigirEnSucursal(actor, idSucursal, "usuarios.consultar");
        Object[] asignacion = datosAcceso.detalleAsignacion(idUsuario, idSucursal).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Asignación no encontrada"));
        Long idAsignacion = ((Number) asignacion[0]).longValue();
        Long idRol = ((Number) asignacion[1]).longValue();
        String nombreRol = (String) asignacion[2];
        boolean rolActivo = Boolean.TRUE.equals(asignacion[3]);
        Set<String> delRol = rolActivo ? Set.copyOf(datosAcceso.permisosDelRol(idRol)) : Set.of();
        java.util.Map<String, String> excepciones = datosAcceso.excepcionesVigentes(idAsignacion).stream()
                .collect(java.util.stream.Collectors.toMap(fila -> (String) fila[0], fila -> (String) fila[1]));
        Set<String> efectivos = acceso.permisos(idUsuario, idSucursal);
        List<AccesoController.PermisoEfectivoVista> detalles = datosAcceso.catalogoPermisosCompleto().stream().map(fila -> {
            String codigo = (String) fila[2];
            String efecto = excepciones.get(codigo);
            boolean permisoRol = delRol.contains(codigo);
            boolean efectivo = efectivos.contains(codigo);
            String origen = "PERMITIR".equals(efecto) || "DENEGAR".equals(efecto) ? "EXCEPCION"
                    : permisoRol ? "ROL" : "NINGUNO";
            return new AccesoController.PermisoEfectivoVista((String) fila[0], (String) fila[1], codigo,
                    (String) fila[3], permisoRol, efecto, efectivo, origen);
        }).toList();
        return new AccesoController.DetallePermisosUsuario(idUsuario, idSucursal, idRol, nombreRol, detalles);
    }

    @Transactional
    public void editarRol(JwtUser actor, Long idRol, String nombre, String descripcion) {
        rolService.editarRol(actor, idRol, nombre, descripcion);
    }

    @Transactional
    public void desactivarRol(JwtUser actor, Long idRol) {
        rolService.desactivarRol(actor, idRol);
    }

    @Transactional
    public void cambiarEstadoUsuario(JwtUser actor, Long idUsuario, boolean activo) {
        usuarioService.cambiarEstadoUsuario(actor, idUsuario, activo);
    }

    @Transactional
    public void restablecerPassword(JwtUser actor, Long idUsuario, String temporal) {
        usuarioService.restablecerPassword(actor, idUsuario, temporal);
    }

    @Transactional
    public void agregarSucursal(JwtUser actor, Long idUsuario, Long idSucursal, Long idRol) {
        sucursalService.agregarSucursal(actor, idUsuario, idSucursal, idRol);
    }

    @Transactional
    public void cambiarRolSucursal(JwtUser actor, Long idUsuario, Long idSucursal, Long idRol) {
        sucursalService.cambiarRolSucursal(actor, idUsuario, idSucursal, idRol);
    }

    @Transactional
    public void quitarSucursal(JwtUser actor, Long idUsuario, Long idSucursal) {
        sucursalService.quitarSucursal(actor, idUsuario, idSucursal);
    }

    @Transactional
    public Sucursal crearSucursal(JwtUser actor, String nombre) {
        return sucursalService.crearSucursal(actor, nombre);
    }
}
