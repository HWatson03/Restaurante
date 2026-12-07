package res.restaurante.restaurante;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;

import res.restaurante.restaurante.acceso.AccesoService;
import res.restaurante.restaurante.acceso.AdministracionAccesoService;
import res.restaurante.restaurante.acceso.repositorio.AccesoRepository;
import res.restaurante.restaurante.acceso.repositorio.UsuarioRepository;
import res.restaurante.restaurante.config.security.JwtService;
import res.restaurante.restaurante.config.security.JwtUser;

@SpringBootTest
class RestauranteApplicationTests {
    @Autowired AccesoRepository accesoRepository;
    @Autowired AccesoService accesoService;
    @Autowired AdministracionAccesoService administracionAccesoService;
    @Autowired JdbcTemplate jdbc;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired JwtService jwtService;

    @Test
    void contextLoads() { }

    @Test
    void postgresCanAcquireAdminGuardAndReadPermissionCatalog() {
        assertEquals(1, accesoRepository.bloquearCambiosAdministradores());
        assertTrue(accesoRepository.contarAdministradoresEfectivos() >= 0);
        assertTrue(accesoRepository.catalogoPermisos().contains("roles.administrar"));
        assertTrue(accesoRepository.contarAdministradoresEnRol(-1L) >= 0);
        assertTrue(accesoRepository.contarAdministradoresFueraDeRol(-1L) >= 0);
        assertTrue(accesoRepository.contarAdministradoresExceptoAsignacion(-1L) >= 0);
        assertFalse(accesoRepository.esAdministradorEfectivo(-1L));
    }

    @Test
    @Transactional
    void permissionRevocationIsVisibleToAnAlreadyIssuedIdentity() {
        Fixture fixture = crearFixture("Supervisor");
        UUID sessionId = UUID.randomUUID();
        Instant now = Instant.now();
        accesoRepository.crearSesion(sessionId, fixture.userId(), "permission-test-refresh-" + sessionId,
                now, now, now.plusSeconds(3600));
        String oldToken = jwtService.createAccessToken(fixture.userId(), "test", "session", sessionId,
                fixture.branchId(), 0);
        JwtUser oldTokenIdentity = jwtService.parseAccessToken(oldToken);
        assertTrue(accesoService.autenticarYRegistrarActividad(oldTokenIdentity));
        assertTrue(accesoService.permisos(oldTokenIdentity.userId(), oldTokenIdentity.branchId())
                .contains("inventario.consultar"));

        jdbc.update("INSERT INTO excepciones_permiso(id_asignacion_usuario_sucursal,permiso_codigo,efecto,id_actor) VALUES (?,?,'DENEGAR',?)",
                fixture.assignmentId(), "inventario.consultar", fixture.userId());
        assertFalse(accesoRepository.excepcionesVigentes(fixture.assignmentId()).isEmpty());
        assertFalse(accesoRepository.detalleAsignacion(fixture.userId(), fixture.branchId()).isEmpty());
        accesoRepository.incrementarVersion(fixture.userId(), fixture.userId());
        accesoRepository.revocarSesionesUsuario(fixture.userId(), fixture.userId());
        assertFalse(accesoService.autenticarYRegistrarActividad(oldTokenIdentity));
        assertFalse(accesoService.permisos(oldTokenIdentity.userId(), oldTokenIdentity.branchId())
                .contains("inventario.consultar"));
    }

    @Test
    @Transactional
    void simultaneousSessionsExpireAfterInactivityAndRefreshCannotBeReused() {
        Fixture fixture = crearFixture("Supervisor");
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        Instant now = Instant.now();
        String firstRefreshHash = "refresh-hash-1-" + first;
        accesoRepository.crearSesion(first, fixture.userId(), firstRefreshHash, now, now, now.plusSeconds(3600));
        accesoRepository.crearSesion(second, fixture.userId(), "refresh-hash-2-" + second, now, now, now.plusSeconds(3600));
        assertTrue(accesoRepository.sesionVigente(fixture.userId(), first, 0));
        assertTrue(accesoRepository.sesionVigente(fixture.userId(), second, 0));
        assertEquals(1, accesoRepository.marcarActividad(first, fixture.userId(), 0));

        jdbc.update("UPDATE sesiones_usuario SET fecha_ultima_actividad=now()-interval '31 minutes' WHERE id_sesion_usuario=?", second);
        assertEquals(0, accesoRepository.marcarActividad(second, fixture.userId(), 0));
        assertEquals(1, accesoRepository.consumirRefresh(0, first, firstRefreshHash));
        assertEquals(0, accesoRepository.consumirRefresh(0, first, firstRefreshHash));
    }

    @Test
    @Transactional
    void userListingDoesNotReturnUsersAssignedOnlyToAnotherBranch() {
        Fixture firstBranch = crearFixture("Supervisor");
        Fixture secondBranch = crearFixture("Supervisor");
        assertEquals(1, accesoRepository.asignacionesDeUsuario(firstBranch.userId()).size());

        var users = usuarioRepository.listarPorSucursalYEstado(firstBranch.branchId(), true, PageRequest.of(0, 20));

        assertTrue(users.getContent().stream().anyMatch(user -> user.getIdUsuario().equals(firstBranch.userId())));
        assertFalse(users.getContent().stream().anyMatch(user -> user.getIdUsuario().equals(secondBranch.userId())));

        jdbc.update("UPDATE usuarios SET activo=false WHERE id_usuario=?", secondBranch.userId());
        var inactiveUsers = usuarioRepository.listarPorSucursalYEstado(secondBranch.branchId(), false, PageRequest.of(0, 20));
        assertTrue(inactiveUsers.getContent().stream().anyMatch(user -> user.getIdUsuario().equals(secondBranch.userId())));
    }

    @Test
    @Transactional
    void administratorInBranchACanCreateAndListUsersInBranchB() {
        Fixture adminBranchA = crearFixture("Administrador");
        Fixture branchB = crearFixture("Supervisor");
        JwtUser admin = new JwtUser(adminBranchA.userId(), "global-admin", "session",
                UUID.randomUUID().toString(), adminBranchA.branchId(), 0);

        String suffix = UUID.randomUUID().toString();
        var created = administracionAccesoService.crearUsuario(admin, "global-" + suffix, null,
                new res.restaurante.restaurante.acceso.PersonaDatos(
                        "ci-" + suffix, "Usuario", "Desde A", null, null, null, null, null, null),
                "ContrasenaTemporal123", branchB.branchId(), branchB.roleId());
        assertTrue(usuarioApareceEnListadoCompleto(admin, branchB.userId()));
        assertTrue(usuarioApareceEnListadoCompleto(admin, created.getIdUsuario()));
    }

    private boolean usuarioApareceEnListadoCompleto(JwtUser actor, Long userId) {
        for (int page = 0; page < 100; page++) {
            var users = administracionAccesoService.listarUsuarios(actor, page, 100, true);
            if (users.getContent().stream().anyMatch(user -> user.getIdUsuario().equals(userId))) return true;
            if (!users.hasNext()) return false;
        }
        return false;
    }

    private Fixture crearFixture(String roleName) {
        String suffix = UUID.randomUUID().toString();
        Long personaId = jdbc.queryForObject("INSERT INTO personas(nombres) VALUES (?) RETURNING id_persona",
                Long.class, "Usuario de prueba");
        Long userId = jdbc.queryForObject("INSERT INTO usuarios(nombre_usuario,id_persona,password_hash) VALUES (?,?,?) RETURNING id_usuario",
                Long.class, "test-" + suffix, personaId, "hash-no-utilizable");
        Long branchId = jdbc.queryForObject("INSERT INTO sucursales(nombre) VALUES (?) RETURNING id_sucursal",
                Long.class, "Sucursal de prueba " + suffix);
        Long roleId = jdbc.queryForObject("SELECT id_rol FROM roles WHERE nombre=?", Long.class, roleName);
        Long assignmentId = jdbc.queryForObject("INSERT INTO asignaciones_usuario_sucursal(id_usuario,id_sucursal,id_rol,es_sucursal_operativa) VALUES (?,?,?,true) RETURNING id_asignacion_usuario_sucursal",
                Long.class, userId, branchId, roleId);
        return new Fixture(userId, branchId, assignmentId, roleId);
    }

    private record Fixture(Long userId, Long branchId, Long assignmentId, Long roleId) { }
}
