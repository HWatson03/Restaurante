package res.restaurante.restaurante.acceso;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.acceso.entidad.Rol;
import res.restaurante.restaurante.acceso.entidad.Persona;
import res.restaurante.restaurante.acceso.entidad.Sucursal;
import res.restaurante.restaurante.acceso.entidad.Usuario;
import res.restaurante.restaurante.acceso.repositorio.PersonaRepository;
import res.restaurante.restaurante.acceso.repositorio.RolRepository;
import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.acceso.repositorio.UsuarioRepository;
import res.restaurante.restaurante.acceso.repositorio.AccesoRepository;
import res.restaurante.restaurante.config.security.JwtUser;

@Service
@RequiredArgsConstructor
class UsuarioService {
    private final UsuarioRepository usuarios;
    private final PersonaRepository personas;
    private final SucursalRepository sucursales;
    private final RolRepository roles;
    private final AccesoRepository datosAcceso;
    private final PasswordEncoder encoder;
    private final AuditoriaAccesoService auditoriaAccesoService;
    private final AutorizacionAdministrativaService autorizacionAdministrativaService;
    private final RolService rolService;

    Usuario crearUsuario(JwtUser actor, String nombreUsuario, Long idPersona, PersonaDatos datosPersona,
                                String passwordTemporal,
                                Long idSucursal, Long idRol) {
        autorizacionAdministrativaService.exigirEnSucursal(actor, idSucursal, "usuarios.administrar");
        if (usuarios.existsByNombreUsuario(nombreUsuario.trim()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Nombre de usuario ya existe");
        Sucursal sucursal = sucursales.findById(idSucursal).filter(Sucursal::isActiva)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sucursal inexistente o inactiva"));
        validarLongitudBCrypt(passwordTemporal);
        Rol rol = roles.findById(idRol).filter(Rol::isActivo).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        rolService.exigirRolNoJefe(rol.getIdRol());
        autorizacionAdministrativaService.exigirGlobalParaAsignarAdministrador(actor, rol.getIdRol());
        if ((idPersona == null) == (datosPersona == null))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Indique idPersona para vincular una persona existente o persona para crearla");
        Persona persona = idPersona != null
                ? personas.findById(idPersona).orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Persona inexistente"))
                : personas.findByCiIgnoreCase(datosPersona.ci().trim()).orElseGet(() -> personas.save(new Persona(
                        datosPersona.ci(), datosPersona.nombres(), datosPersona.paterno(), datosPersona.materno(),
                        datosPersona.email(), datosPersona.telefono(), datosPersona.direccion(),
                        datosPersona.fecNacimiento(), datosPersona.tipoSexo())));
        Usuario usuario = usuarios.save(new Usuario(nombreUsuario.trim(), persona, encoder.encode(passwordTemporal), true));
        datosAcceso.crearAsignacion(usuario.getIdUsuario(), sucursal.getIdSucursal(), rol.getIdRol(), true, actor.userId());
        auditoriaAccesoService.evento(actor.userId(), usuario.getIdUsuario(), idSucursal, "USUARIO_CREADO", "{\"rolId\":" + idRol + "}");
        return usuario;
    }

    Page<Usuario> listarUsuarios(JwtUser actor, int pagina, int tamano, boolean activo) {
        autorizacionAdministrativaService.exigir(actor, "usuarios.consultar");
        validarPaginacion(pagina, tamano);
        if (autorizacionAdministrativaService.administradorGlobal(actor)) return usuarios.listarPorEstado(activo, PageRequest.of(pagina, tamano));
        return usuarios.listarPorSucursalYEstado(actor.branchId(), activo, PageRequest.of(pagina, tamano));
    }

    void cambiarEstadoUsuario(JwtUser actor, Long idUsuario, boolean activo) {
        if (!activo) autorizacionAdministrativaService.exigirNoJefe(idUsuario);
        Usuario usuario = usuarios.findById(idUsuario).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (datosAcceso.esAdministradorEfectivo(idUsuario) && !autorizacionAdministrativaService.administradorGlobal(actor))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo un administrador global puede activar o desactivar administradores");
        autorizacionAdministrativaService.exigirEnTodasLasSucursales(actor, idUsuario, "usuarios.administrar");
        if (!activo) datosAcceso.bloquearCambiosAdministradores();
        if (usuario.isActivo() == activo) return;
        if (!activo && datosAcceso.esAdministradorEfectivo(idUsuario) && datosAcceso.contarAdministradoresEfectivos() <= 1)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No se puede desactivar el último administrador activo");
        usuario.setActivo(activo);
        usuarios.save(usuario);
        if (!activo) datosAcceso.revocarSesionesUsuario(idUsuario, actor.userId());
        auditoriaAccesoService.evento(actor.userId(), idUsuario, null, activo ? "USUARIO_ACTIVADO" : "USUARIO_DESACTIVADO",
                "{\"activoAnterior\":" + !activo + ",\"activoNuevo\":" + activo + "}");
    }

    void restablecerPassword(JwtUser actor, Long idUsuario, String temporal) {
        Usuario usuario = usuarios.findById(idUsuario).filter(Usuario::isActivo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (datosAcceso.esAdministradorEfectivo(idUsuario) && !autorizacionAdministrativaService.administradorGlobal(actor))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo un administrador global puede restablecer la contraseña de otro administrador");
        autorizacionAdministrativaService.exigirEnTodasLasSucursales(actor, idUsuario, "usuarios.administrar");
        validarLongitudBCrypt(temporal);
        usuario.restablecerPassword(encoder.encode(temporal));
        usuarios.save(usuario);
        datosAcceso.revocarSesionesUsuario(idUsuario, actor.userId());
        auditoriaAccesoService.evento(actor.userId(), idUsuario, null, "PASSWORD_RESTABLECIDO", "{}");
    }

    static void validarPaginacion(int pagina, int tamano) {
        if (pagina < 0 || tamano < 1 || tamano > 100)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Paginación inválida (tamaño entre 1 y 100)");
    }

    static void validarLongitudBCrypt(String password) {
        if (password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña no puede superar 72 bytes UTF-8");
    }
}
