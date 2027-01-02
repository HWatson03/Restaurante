package res.restaurante.restaurante.acceso;

import java.util.List;
import java.util.Set;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import res.restaurante.restaurante.acceso.entidad.Rol;
import res.restaurante.restaurante.acceso.entidad.Sucursal;
import res.restaurante.restaurante.acceso.entidad.Usuario;
import res.restaurante.restaurante.config.api.PaginacionApi;
import res.restaurante.restaurante.config.security.CurrentUser;
import res.restaurante.restaurante.config.security.JwtUser;

import static res.restaurante.restaurante.acceso.AccesoDto.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/acceso")
public class AccesoController {
    private final AdministracionAccesoService administracion;
    private final AccesoService acceso;

    @GetMapping("/yo")
    @PreAuthorize("isAuthenticated()")
    public Identidad yo() {
        JwtUser user = CurrentUser.actual();
        return new Identidad(user.userId(), user.subject(), user.branchId(), acceso.permisos(user.userId(), user.branchId()));
    }

    @GetMapping("/permisos")
    @PreAuthorize("isAuthenticated()")
    public Set<String> permisos() {
        JwtUser user = CurrentUser.actual();
        return acceso.permisos(user.userId(), user.branchId());
    }

    /* ---------- Usuarios ---------- */

    @GetMapping("/usuarios")
    @PreAuthorize("@permisoAutorizacion.tieneOGlobal('usuarios.consultar')")
    public PaginacionApi<UsuarioRespuesta> usuarios(
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano,
            @RequestParam(defaultValue = "true") boolean activo) {
        Page<Usuario> page = administracion.listarUsuarios(CurrentUser.actual(), pagina, tamano, activo);
        return PaginacionApi.desde(page.map(UsuarioRespuesta::desde));
    }

    @PostMapping("/usuarios")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#request.idSucursal(), 'usuarios.administrar')")
    public UsuarioRespuesta crearUsuario(@Valid @RequestBody CrearUsuario request) {
        Usuario u = administracion.crearUsuario(
                CurrentUser.actual(),
                request.nombreUsuario(),
                request.idPersona(),
                request.persona(),
                request.passwordTemporal(),
                request.idSucursal(),
                request.idRol());
        return UsuarioRespuesta.desde(u);
    }

    @PatchMapping("/usuarios/{idUsuario}/activo")
    @PreAuthorize("@permisoAutorizacion.tieneOGlobal('usuarios.administrar')")
    public void estadoUsuario(@PathVariable Long idUsuario, @Valid @RequestBody EstadoUsuario request) {
        administracion.cambiarEstadoUsuario(CurrentUser.actual(), idUsuario, request.activo());
    }

    @PatchMapping("/usuarios/{idUsuario}/password-temporal")
    @PreAuthorize("@permisoAutorizacion.tieneOGlobal('usuarios.administrar')")
    public void restablecerPassword(@PathVariable Long idUsuario, @Valid @RequestBody PasswordTemporal request) {
        administracion.restablecerPassword(CurrentUser.actual(), idUsuario, request.passwordTemporal());
    }

    /* ---------- Asignaciones por sucursal y excepciones ---------- */

    @PostMapping("/usuarios/{idUsuario}/sucursales")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#request.idSucursal(), 'sucursales.administrar')")
    public void agregarSucursal(@PathVariable Long idUsuario, @Valid @RequestBody AsignarSucursal request) {
        administracion.agregarSucursal(CurrentUser.actual(), idUsuario, request.idSucursal(), request.idRol());
    }

    @GetMapping("/usuarios/{idUsuario}/sucursales")
    @PreAuthorize("@permisoAutorizacion.tieneOGlobal('sucursales.administrar')")
    public List<AsignacionSucursalVista> asignacionesUsuario(@PathVariable Long idUsuario) {
        return administracion.asignacionesDeUsuario(CurrentUser.actual(), idUsuario);
    }

    @PatchMapping("/usuarios/{idUsuario}/sucursales/{idSucursal}/rol")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'usuarios.administrar')")
    public void cambiarRolSucursal(
            @PathVariable Long idUsuario,
            @PathVariable Long idSucursal,
            @Valid @RequestBody CambiarRol request) {
        administracion.cambiarRolSucursal(CurrentUser.actual(), idUsuario, idSucursal, request.idRol());
    }

    @DeleteMapping("/usuarios/{idUsuario}/sucursales/{idSucursal}")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'sucursales.administrar')")
    public void quitarSucursal(@PathVariable Long idUsuario, @PathVariable Long idSucursal) {
        administracion.quitarSucursal(CurrentUser.actual(), idUsuario, idSucursal);
    }

    @PatchMapping("/usuarios/{idUsuario}/sucursales/{idSucursal}/operativa")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'sucursales.administrar')")
    public void sucursalOperativa(@PathVariable Long idUsuario, @PathVariable Long idSucursal) {
        administracion.asignarSucursalOperativa(CurrentUser.actual(), idUsuario, idSucursal);
    }

    @PatchMapping("/usuarios/{idUsuario}/sucursales/{idSucursal}/excepciones")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'permisos.asignar')")
    public void excepcion(
            @PathVariable Long idUsuario,
            @PathVariable Long idSucursal,
            @RequestParam String permiso,
            @RequestParam String efecto) {
        administracion.cambiarExcepcion(CurrentUser.actual(), idUsuario, idSucursal, permiso, efecto);
    }

    @GetMapping("/usuarios/{idUsuario}/sucursales/{idSucursal}/permisos")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'usuarios.consultar')")
    public DetallePermisosUsuario permisosUsuario(@PathVariable Long idUsuario, @PathVariable Long idSucursal) {
        return administracion.detallePermisosUsuario(CurrentUser.actual(), idUsuario, idSucursal);
    }

    /* ---------- Roles y sucursales ---------- */

    @PostMapping("/roles")
    @PreAuthorize("@permisoAutorizacion.tiene('roles.administrar')")
    public RolRespuesta crearRol(@Valid @RequestBody CrearRol request) {
        Rol r = administracion.crearRol(CurrentUser.actual(), request.nombre(), request.descripcion(), request.permisos());
        return new RolRespuesta(r.getIdRol(), r.getNombre(), r.getDescripcion(), request.permisos(), r.isProtegido());
    }

    @GetMapping("/roles")
    @PreAuthorize("@permisoAutorizacion.tiene('roles.administrar')")
    public List<RolRespuesta> roles() {
        return administracion.listarRoles(CurrentUser.actual()).stream()
                .map(r -> new RolRespuesta(
                        r.getIdRol(),
                        r.getNombre(),
                        r.getDescripcion(),
                        Set.copyOf(administracion.permisosRol(r.getIdRol())),
                        r.isProtegido()))
                .toList();
    }

    @PatchMapping("/roles/{idRol}/datos")
    @PreAuthorize("@permisoAutorizacion.tiene('roles.administrar')")
    public void editarRol(@PathVariable Long idRol, @Valid @RequestBody EditarRol request) {
        administracion.editarRol(CurrentUser.actual(), idRol, request.nombre(), request.descripcion());
    }

    @PatchMapping("/roles/{idRol}/permisos")
    @PreAuthorize("@permisoAutorizacion.tiene('roles.administrar')")
    public void permisosRol(@PathVariable Long idRol, @Valid @RequestBody PermisosRol request) {
        administracion.reemplazarPermisosRol(CurrentUser.actual(), idRol, request.permisos());
    }

    @DeleteMapping("/roles/{idRol}")
    @PreAuthorize("@permisoAutorizacion.tiene('roles.administrar')")
    public void desactivarRol(@PathVariable Long idRol) {
        administracion.desactivarRol(CurrentUser.actual(), idRol);
    }

    @GetMapping("/sucursales")
    @PreAuthorize("@permisoAutorizacion.tieneOGlobal('sucursales.administrar')")
    public List<SucursalRespuesta> sucursales() {
        return administracion.listarSucursales(CurrentUser.actual()).stream()
                .map(s -> new SucursalRespuesta(s.getIdSucursal(), s.getNombre(), s.isActiva()))
                .toList();
    }

    @PostMapping("/sucursales")
    @PreAuthorize("@permisoAutorizacion.tiene('roles.administrar')")
    public SucursalRespuesta crearSucursal(@Valid @RequestBody CrearSucursal request) {
        Sucursal s = administracion.crearSucursal(CurrentUser.actual(), request.nombre());
        return new SucursalRespuesta(s.getIdSucursal(), s.getNombre(), s.isActiva());
    }

    @GetMapping("/catalogo-permisos")
    @PreAuthorize("@permisoAutorizacion.tiene('roles.administrar')")
    public List<PermisoVista> catalogo() {
        return administracion.catalogoPermisos(CurrentUser.actual());
    }
}
