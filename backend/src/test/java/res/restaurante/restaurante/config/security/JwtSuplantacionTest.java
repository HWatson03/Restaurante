package res.restaurante.restaurante.config.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

/** El token de suplantación lleva el claim "act" con el jefe; el token normal no. Sin base de datos. */
class JwtSuplantacionTest {
    private final JwtService jwt = new JwtService("prueba-secreta-de-al-menos-32-bytes-para-hs256", 900_000L, 604_800_000L);

    @Test
    void tokenNormalNoEsSuplantacion() {
        UUID sesion = UUID.randomUUID();
        JwtUser usuario = jwt.parseAccessToken(jwt.createAccessToken(7L, "cajera", "session", sesion, 2L, 3L));
        assertNull(usuario.actorId());
        assertFalse(usuario.suplantado());
        assertEquals(7L, usuario.userId());
    }

    @Test
    void tokenDeSuplantacionConservaElJefeYLaIdentidadDestino() {
        UUID sesion = UUID.randomUUID();
        String token = jwt.createAccessToken(7L, "cajera", "session", sesion, 2L, 3L, 1L);
        JwtUser usuario = jwt.parseAccessToken(token);
        assertEquals(7L, usuario.userId(), "la sesión actúa como el usuario destino");
        assertEquals(1L, usuario.actorId(), "queda registrado quién entró");
        assertTrue(usuario.suplantado());
        assertEquals(2L, usuario.branchId());
    }

    @Test
    void refreshDeSuplantacionTambienLlevaElJefe() {
        UUID sesion = UUID.randomUUID();
        String refresh = jwt.createRefreshToken(7L, "cajera", "session", sesion, 2L, 3L, 1L);
        assertEquals(1L, jwt.parseRefreshToken(refresh).actorId());
    }
}
