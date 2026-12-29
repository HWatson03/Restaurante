package res.restaurante.restaurante.acceso;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import res.restaurante.restaurante.acceso.entidad.Usuario;
import res.restaurante.restaurante.acceso.repositorio.AccesoRepository;
import res.restaurante.restaurante.config.security.JwtService;

@Service
@RequiredArgsConstructor
class SesionUsuarioService {
    private final AccesoRepository datosAcceso;
    private final JwtService jwt;

    AutenticacionService.TokenRespuesta emitir(Usuario usuario, Long sucursal, Long actorId) {
        UUID sessionId = UUID.randomUUID();
        Instant now = Instant.now();
        String refresh = jwt.createRefreshToken(usuario.getIdUsuario(), usuario.getNombreUsuario(), "session", sessionId,
                sucursal, usuario.getVersionSeguridad(), actorId);
        String access = jwt.createAccessToken(usuario.getIdUsuario(), usuario.getNombreUsuario(), "session", sessionId,
                sucursal, usuario.getVersionSeguridad(), actorId);
        datosAcceso.crearSesion(sessionId, usuario.getIdUsuario(), sha256(refresh), now, now,
                now.plusMillis(jwt.refreshExpirationMs()));
        long accessExpiresIn = (jwt.accessExpirationMs() + 999) / 1000;
        return new AutenticacionService.TokenRespuesta(access, refresh, "Bearer", accessExpiresIn, sucursal, usuario.isDebeCambiarPassword());
    }

    static String sha256(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
