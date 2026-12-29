package res.restaurante.restaurante.acceso;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.acceso.entidad.Rol;
import res.restaurante.restaurante.acceso.repositorio.AccesoRepository;
import res.restaurante.restaurante.acceso.repositorio.PersonaRepository;
import res.restaurante.restaurante.acceso.repositorio.RolRepository;
import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.acceso.repositorio.UsuarioRepository;
import res.restaurante.restaurante.config.security.JwtUser;

class AdministracionAccesoServiceTest {
    private UsuarioRepository usuarios;
    private PersonaRepository personas;
    private SucursalRepository sucursales;
    private RolRepository roles;
    private AccesoRepository datos;
    private PasswordEncoder encoder;
    private AccesoService acceso;
    private AdministracionAccesoService servicio;
    private JwtUser admin;
    private Rol rol;

    @BeforeEach
    void preparar() {
        usuarios = mock(UsuarioRepository.class);
        personas = mock(PersonaRepository.class);
        sucursales = mock(SucursalRepository.class);
        roles = mock(RolRepository.class);
        datos = mock(AccesoRepository.class);
        acceso = mock(AccesoService.class);
        encoder = mock(PasswordEncoder.class);
        var auditoria = new AuditoriaAccesoService(datos);
        var permisos = new AutorizacionAdministrativaService(usuarios, sucursales, roles, datos, acceso);
        var gestionRoles = new RolService(usuarios, roles, datos, acceso, auditoria, permisos);
        var gestionSucursales = new SucursalService(usuarios, sucursales, roles, datos, auditoria, permisos, gestionRoles);
        var gestionUsuarios = new UsuarioService(usuarios, personas, sucursales, roles, datos, encoder,
                auditoria, permisos, gestionRoles);
        servicio = new AdministracionAccesoService(usuarios, roles, datos, acceso, auditoria, permisos,
                gestionRoles, gestionSucursales, gestionUsuarios);
        admin = new JwtUser(1L, "admin", "session", "00000000-0000-0000-0000-000000000001", 1L, 0L);
        rol = new Rol("Administrador", "Administración");
        when(acceso.permisos(1L, 1L)).thenReturn(Set.of("roles.administrar"));
        when(acceso.catalogoPermisos()).thenReturn(Set.of("roles.administrar", "inventario.consultar"));
        when(roles.findById(7L)).thenReturn(Optional.of(rol));
    }

    @Test
    void noPermiteQuitarPermisoAlUltimoAdministrador() {
        when(datos.permisosDelRol(7L)).thenReturn(java.util.List.of("roles.administrar"));
        when(datos.contarAdministradoresEnRol(7L)).thenReturn(1L);
        when(datos.contarAdministradoresFueraDeRol(7L)).thenReturn(0L);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.reemplazarPermisosRol(admin, 7L, Set.of("inventario.consultar")));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(datos, never()).borrarPermisosRol(7L);
    }

    @Test
    void revocaSesionesCuandoSeModificanPermisosDeRol() {
        when(datos.permisosDelRol(7L)).thenReturn(java.util.List.of("roles.administrar"));
        when(datos.contarAdministradoresEnRol(7L)).thenReturn(1L);
        when(datos.contarAdministradoresFueraDeRol(7L)).thenReturn(1L);

        servicio.reemplazarPermisosRol(admin, 7L, Set.of("roles.administrar", "inventario.consultar"));

        verify(datos).incrementarVersionUsuariosRol(7L, admin.userId());
        verify(datos).revocarSesionesRol(7L, admin.userId());
    }

    @Test
    void resetPasswordRequiresChangeAndRevokesOldSessions() {
        var usuario = new res.restaurante.restaurante.acceso.entidad.Usuario(
                "cajera", new res.restaurante.restaurante.acceso.entidad.Persona(
                        null, "Cajera de prueba", null, null, null, null, null, null, null),
                "hash-anterior", false);
        when(usuarios.findById(8L)).thenReturn(Optional.of(usuario));
        when(encoder.encode("NuevaClaveTemporal123")).thenReturn("hash-temporal-nuevo");
        when(usuarios.save(usuario)).thenReturn(usuario);

        servicio.restablecerPassword(admin, 8L, "NuevaClaveTemporal123");

        assertTrue(usuario.isDebeCambiarPassword());
        assertEquals("hash-temporal-nuevo", usuario.getPasswordHash());
        verify(datos).revocarSesionesUsuario(8L, admin.userId());
    }

    @Test
    void branchAdministratorCannotChangeAssignmentInAnotherBranch() {
        JwtUser branchAdmin = new JwtUser(2L, "branch-admin", "session", "session-id", 1L, 0L);
        when(acceso.permisos(2L, 1L)).thenReturn(Set.of("sucursales.administrar"));
        when(acceso.permisos(2L, 2L)).thenReturn(Set.of());

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.quitarSucursal(branchAdmin, 10L, 2L));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(datos, never()).bloquearCambiosAdministradores();
    }

    @Test
    void cannotDeactivateTheLastAdministrator() {
        var usuario = new res.restaurante.restaurante.acceso.entidad.Usuario(
                "admin2", new res.restaurante.restaurante.acceso.entidad.Persona(
                        null, "Segundo administrador", null, null, null, null, null, null, null),
                "hash", false);
        when(usuarios.findById(8L)).thenReturn(Optional.of(usuario));
        when(datos.esAdministradorEfectivo(8L)).thenReturn(true);
        when(datos.contarAdministradoresEfectivos()).thenReturn(1L);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.cambiarEstadoUsuario(admin, 8L, false));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(usuarios, never()).save(usuario);
    }

    @Test
    void branchAdministratorCannotAssignGlobalAdministratorRole() {
        JwtUser branchAdmin = new JwtUser(2L, "branch-admin", "session", "session-id", 1L, 0L);
        when(acceso.permisos(2L, 1L)).thenReturn(Set.of("usuarios.administrar"));
        when(acceso.permisos(2L, 2L)).thenReturn(Set.of("usuarios.administrar"));
        when(sucursales.findById(2L)).thenReturn(Optional.of(new res.restaurante.restaurante.acceso.entidad.Sucursal("Sucursal B")));
        Rol rolGlobal = mock(Rol.class);
        when(rolGlobal.isActivo()).thenReturn(true);
        when(rolGlobal.getIdRol()).thenReturn(7L);
        when(roles.findById(7L)).thenReturn(Optional.of(rolGlobal));
        when(datos.permisosDelRol(7L)).thenReturn(java.util.List.of("roles.administrar"));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.crearUsuario(branchAdmin, "nuevo-admin", null,
                        new PersonaDatos("1234567", "Nuevo", "Administrador", null, null, null, null, null, null),
                        "ClaveTemporalSegura123", 2L, 7L));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(usuarios, never()).save(any(res.restaurante.restaurante.acceso.entidad.Usuario.class));
    }

    @Test
    void branchAdministratorCannotGrantGlobalAdminPermissionAsException() {
        JwtUser branchAdmin = new JwtUser(2L, "branch-admin", "session", "session-id", 1L, 0L);
        when(acceso.permisos(2L, 1L)).thenReturn(Set.of("permisos.asignar"));
        when(acceso.permisos(2L, 2L)).thenReturn(Set.of("permisos.asignar"));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.cambiarExcepcion(branchAdmin, 10L, 2L, "roles.administrar", "PERMITIR"));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(datos, never()).buscarAsignacion(10L, 2L);
    }

    @Test
    void branchAdministratorCannotResetGlobalAdministratorPassword() {
        JwtUser branchAdmin = new JwtUser(2L, "branch-admin", "session", "session-id", 1L, 0L);
        var globalAdmin = new res.restaurante.restaurante.acceso.entidad.Usuario(
                "global-admin", new res.restaurante.restaurante.acceso.entidad.Persona(
                        null, "Administrador global", null, null, null, null, null, null, null),
                "hash", false);
        when(usuarios.findById(8L)).thenReturn(Optional.of(globalAdmin));
        when(datos.esAdministradorEfectivo(8L)).thenReturn(true);
        when(acceso.permisos(2L, 1L)).thenReturn(Set.of("usuarios.administrar"));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.restablecerPassword(branchAdmin, 8L, "NuevaClaveTemporal123"));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(usuarios, never()).save(globalAdmin);
    }

    @Test
    void branchAdministratorCannotDeactivateGlobalAdministrator() {
        JwtUser branchAdmin = new JwtUser(2L, "branch-admin", "session", "session-id", 1L, 0L);
        var globalAdmin = new res.restaurante.restaurante.acceso.entidad.Usuario(
                "global-admin", new res.restaurante.restaurante.acceso.entidad.Persona(
                        null, "Administrador global", null, null, null, null, null, null, null),
                "hash", false);
        when(usuarios.findById(8L)).thenReturn(Optional.of(globalAdmin));
        when(datos.esAdministradorEfectivo(8L)).thenReturn(true);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.cambiarEstadoUsuario(branchAdmin, 8L, false));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(usuarios, never()).save(globalAdmin);
    }
}
