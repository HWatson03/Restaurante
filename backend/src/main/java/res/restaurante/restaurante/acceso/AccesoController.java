package res.restaurante.restaurante.acceso;

import java.util.List;
import java.util.Set;
import java.time.LocalDate;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.acceso.entidad.Rol;
import res.restaurante.restaurante.acceso.entidad.Sucursal;
import res.restaurante.restaurante.acceso.entidad.Usuario;
import res.restaurante.restaurante.config.api.PaginacionApi;
import res.restaurante.restaurante.config.security.JwtUser;

@RestController
@RequestMapping("/api/v1/acceso")
public class AccesoController {
    private final AdministracionAccesoService administracion;
    private final AccesoService acceso;

    public AccesoController(AdministracionAccesoService administracion, AccesoService acceso) {
        this.administracion = administracion;
        this.acceso = acceso;
    }

    @GetMapping("/yo")
    public Identidad yo(Authentication auth) {
        JwtUser user = principal(auth);
        return new Identidad(user.userId(), user.subject(), user.branchId(), acceso.permisos(user.userId(), user.branchId()));
    }

    @GetMapping("/permisos")
    public Set<String> permisos(Authentication auth) {
        JwtUser user = principal(auth);
        return acceso.permisos(user.userId(), user.branchId());
    }

    @GetMapping("/usuarios")
    public PaginacionApi<UsuarioRespuesta> usuarios(Authentication auth,
                                                    @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "20") int tamano,
                                                    @RequestParam(defaultValue = "true") boolean activo) {
        Page<Usuario> page = administracion.listarUsuarios(principal(auth), pagina, tamano, activo);
        return PaginacionApi.desde(page.map(AccesoController::respuestaUsuario));
    }

    @PostMapping("/usuarios")
    public UsuarioRespuesta crearUsuario(Authentication auth, @Valid @RequestBody CrearUsuario request) {
        Usuario u = administracion.crearUsuario(principal(auth), request.nombreUsuario(), request.idPersona(),
                request.persona(),
                request.passwordTemporal(), request.idSucursal(), request.idRol());
        return respuestaUsuario(u);
    }

    @PatchMapping("/usuarios/{idUsuario}/activo")
    public void estadoUsuario(Authentication auth, @PathVariable Long idUsuario, @Valid @RequestBody EstadoUsuario request) {
        administracion.cambiarEstadoUsuario(principal(auth), idUsuario, request.activo());
    }

    @PatchMapping("/usuarios/{idUsuario}/password-temporal")
    public void restablecerPassword(Authentication auth, @PathVariable Long idUsuario, @Valid @RequestBody PasswordTemporal request) {
        administracion.restablecerPassword(principal(auth), idUsuario, request.passwordTemporal());
    }

    @PostMapping("/usuarios/{idUsuario}/sucursales")
    public void agregarSucursal(Authentication auth, @PathVariable Long idUsuario, @Valid @RequestBody AsignarSucursal request) {
        administracion.agregarSucursal(principal(auth), idUsuario, request.idSucursal(), request.idRol());
    }

    @GetMapping("/usuarios/{idUsuario}/sucursales")
    public List<AsignacionSucursalVista> asignacionesUsuario(Authentication auth, @PathVariable Long idUsuario) {
        return administracion.asignacionesDeUsuario(principal(auth), idUsuario);
    }

    @PatchMapping("/usuarios/{idUsuario}/sucursales/{idSucursal}/rol")
    public void cambiarRolSucursal(Authentication auth, @PathVariable Long idUsuario, @PathVariable Long idSucursal,
                                   @Valid @RequestBody CambiarRol request) {
        administracion.cambiarRolSucursal(principal(auth), idUsuario, idSucursal, request.idRol());
    }

    @DeleteMapping("/usuarios/{idUsuario}/sucursales/{idSucursal}")
    public void quitarSucursal(Authentication auth, @PathVariable Long idUsuario, @PathVariable Long idSucursal) {
        administracion.quitarSucursal(principal(auth), idUsuario, idSucursal);
    }

    @PatchMapping("/usuarios/{idUsuario}/sucursales/{idSucursal}/operativa")
    public void sucursalOperativa(Authentication auth, @PathVariable Long idUsuario, @PathVariable Long idSucursal) {
        administracion.asignarSucursalOperativa(principal(auth), idUsuario, idSucursal);
    }

    @PostMapping("/roles")
    public RolRespuesta crearRol(Authentication auth, @Valid @RequestBody CrearRol request) {
        Rol r = administracion.crearRol(principal(auth), request.nombre(), request.descripcion(), request.permisos());
        return new RolRespuesta(r.getIdRol(), r.getNombre(), r.getDescripcion(), request.permisos(), r.isProtegido());
    }

    @GetMapping("/roles")
    public List<RolRespuesta> roles(Authentication auth) {
        return administracion.listarRoles(principal(auth)).stream().map(r -> new RolRespuesta(r.getIdRol(), r.getNombre(),
                r.getDescripcion(), Set.copyOf(administracion.permisosRol(r.getIdRol())), r.isProtegido())).toList();
    }

    @PatchMapping("/roles/{idRol}/datos")
    public void editarRol(Authentication auth, @PathVariable Long idRol, @Valid @RequestBody EditarRol request) {
        administracion.editarRol(principal(auth), idRol, request.nombre(), request.descripcion());
    }

    @PatchMapping("/roles/{idRol}/permisos")
    public void permisosRol(Authentication auth, @PathVariable Long idRol, @Valid @RequestBody PermisosRol request) {
        administracion.reemplazarPermisosRol(principal(auth), idRol, request.permisos());
    }

    @DeleteMapping("/roles/{idRol}")
    public void desactivarRol(Authentication auth, @PathVariable Long idRol) {
        administracion.desactivarRol(principal(auth), idRol);
    }

    @GetMapping("/sucursales")
    public List<SucursalRespuesta> sucursales(Authentication auth) {
        return administracion.listarSucursales(principal(auth)).stream()
                .map(s -> new SucursalRespuesta(s.getIdSucursal(), s.getNombre(), s.isActiva())).toList();
    }

    @PostMapping("/sucursales")
    public SucursalRespuesta crearSucursal(Authentication auth, @Valid @RequestBody CrearSucursal request) {
        Sucursal s = administracion.crearSucursal(principal(auth), request.nombre());
        return new SucursalRespuesta(s.getIdSucursal(), s.getNombre(), s.isActiva());
    }

    @PatchMapping("/usuarios/{idUsuario}/sucursales/{idSucursal}/excepciones")
    public void excepcion(Authentication auth, @PathVariable Long idUsuario, @PathVariable Long idSucursal,
                          @RequestParam String permiso, @RequestParam String efecto) {
        administracion.cambiarExcepcion(principal(auth), idUsuario, idSucursal, permiso, efecto);
    }

    @GetMapping("/usuarios/{idUsuario}/sucursales/{idSucursal}/permisos")
    public DetallePermisosUsuario permisosUsuario(Authentication auth, @PathVariable Long idUsuario, @PathVariable Long idSucursal) {
        return administracion.detallePermisosUsuario(principal(auth), idUsuario, idSucursal);
    }

    @GetMapping("/catalogo-permisos")
    public List<PermisoVista> catalogo(Authentication auth) {
        return administracion.catalogoPermisos(principal(auth));
    }

    private static JwtUser principal(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof JwtUser user))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return user;
    }

    private static UsuarioRespuesta respuestaUsuario(Usuario usuario) {
        var persona = usuario.getPersona();
        var vistaPersona = new PersonaRespuesta(persona.getIdPersona(), persona.getCi(), persona.getNombres(),
                persona.getPaterno(), persona.getMaterno(), persona.getEmail(), persona.getTelefono(),
                persona.getDireccion(), persona.getFecNacimiento(), persona.getTipoSexo());
        return new UsuarioRespuesta(usuario.getIdUsuario(), usuario.getNombreUsuario(),
                persona.getNombreCompleto(), vistaPersona, usuario.isActivo());
    }

    public record CrearUsuario(@NotBlank @Size(max = 80) String nombreUsuario,
                               Long idPersona, @Valid PersonaDatos persona,
                               @NotBlank @Size(min = 12, max = 72) String passwordTemporal, @NotNull Long idSucursal,
                               @NotNull Long idRol) {
    }

    public record CrearRol(@NotBlank @Size(max = 80) String nombre, @Size(max = 240) String descripcion,
                           @NotNull Set<String> permisos) {
    }

    public record EditarRol(@NotBlank @Size(max = 80) String nombre, @Size(max = 240) String descripcion) {
    }

    public record PermisosRol(@NotNull Set<String> permisos) {
    }

    public record EstadoUsuario(@NotNull Boolean activo) {
    }

    public record PasswordTemporal(@NotBlank @Size(min = 12, max = 72) String passwordTemporal) {
    }

    public record AsignarSucursal(@NotNull Long idSucursal, @NotNull Long idRol) {
    }

    public record CambiarRol(@NotNull Long idRol) {
    }

    public record CrearSucursal(@NotBlank @Size(max = 120) String nombre) {
    }

    public record Identidad(Long idUsuario, String nombreUsuario, Long idSucursal, Set<String> permisos) {
    }

    public record UsuarioRespuesta(Long idUsuario, String nombreUsuario, String nombreCompleto,
                                   PersonaRespuesta persona, boolean activo) {
    }

    public record PersonaRespuesta(Long idPersona, String ci, String nombres, String paterno, String materno,
                                   String email, String telefono, String direccion, LocalDate fecNacimiento,
                                   String tipoSexo) {
    }

    public record RolRespuesta(Long idRol, String nombre, String descripcion, Set<String> permisos, boolean protegido) {
    }

    public record SucursalRespuesta(Long idSucursal, String nombre, boolean activa) {
    }

    public record AsignacionSucursalVista(Long idSucursal, String nombreSucursal, Long idRol, String nombreRol,
                                          boolean operativa, boolean activa) {
    }

    public record PermisoVista(String modulo, String nombre, String codigo, String descripcion) {
    }

    public record PermisoEfectivoVista(String modulo, String nombre, String codigo, String descripcion,
                                       boolean concedidoPorRol, String excepcion, boolean efectivo, String origen) {
    }

    public record DetallePermisosUsuario(Long idUsuario, Long idSucursal, Long idRol, String nombreRol,
                                         List<PermisoEfectivoVista> permisos) {
    }
}
