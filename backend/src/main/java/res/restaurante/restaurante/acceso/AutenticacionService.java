package res.restaurante.restaurante.acceso;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.acceso.entidad.Usuario;
import res.restaurante.restaurante.acceso.repositorio.UsuarioRepository;
import res.restaurante.restaurante.acceso.repositorio.AccesoRepository;
import res.restaurante.restaurante.config.security.JwtService;
import res.restaurante.restaurante.config.security.JwtUser;

@Service
@RequiredArgsConstructor
public class AutenticacionService {
    private final UsuarioRepository usuarios;
    private final AccesoRepository datosAcceso;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwt;
    private final AdministradorInicialService administradorInicialService;
    private final CredencialesService credencialesService;
    private final SesionUsuarioService sesionUsuarioService;

    public static final String ROL_JEFE_SISTEMA = "Jefe del sistema";

    @Transactional(readOnly = true)
    public boolean permiteAdministradorInicial() {
        return administradorInicialService.permiteAdministradorInicial();
    }

    @Transactional
    public TokenRespuesta crearAdministradorInicial(String nombreUsuario, PersonaDatos datosPersona,
                                                     String password, String nombreSucursal) {
        return administradorInicialService.crearAdministradorInicial(nombreUsuario, datosPersona, password, nombreSucursal);
    }

    @Transactional
    public TokenRespuesta iniciarSesion(String nombreUsuario, String password) {
        Usuario usuario = usuarios.findByNombreUsuario(nombreUsuario.trim())
                .filter(Usuario::isActivo)
                .filter(u -> passwordEncoder.matches(password, u.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario o contraseña incorrectos"));
        Long sucursal = datosAcceso.buscarSucursalOperativa(usuario.getIdUsuario()).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "El usuario no tiene sucursal operativa asignada"));
        return sesionUsuarioService.emitir(usuario, sucursal, null);
    }

    /**
     * Entrar como otro usuario sin contraseña. Exclusivo del jefe del sistema, con cualquier rol como destino.
     * Sin límite de duración absoluta; la sesión queda registrada y se puede cerrar como cualquier otra.
     */
    @Transactional
    public TokenRespuesta suplantar(JwtUser actor, Long idUsuario, Long idSucursal) {
        if (actor.suplantado())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ya está usando otra cuenta; termine esa sesión antes");
        if (!datosAcceso.esJefeSistema(actor.userId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo el jefe del sistema puede entrar como otro usuario");
        if (actor.userId().equals(idUsuario))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No puede entrar con su propia cuenta");
        Usuario destino = usuarios.findById(idUsuario).filter(Usuario::isActivo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario inexistente o inactivo"));
        if (!datosAcceso.asignadoActivoEnSucursal(idUsuario, idSucursal))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "El usuario no tiene asignación activa en esa sucursal");
        datosAcceso.registrarEvento(actor.userId(), idUsuario, idSucursal, "SUPLANTACION_INICIADA", "{}");
        return sesionUsuarioService.emitir(destino, idSucursal, actor.userId());
    }

    @Transactional
    public TokenRespuesta renovar(String refreshToken) {
        JwtUser claims;
        try { claims = jwt.parseRefreshToken(refreshToken); }
        catch (RuntimeException ex) { throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token inválido"); }
        String tokenHash = SesionUsuarioService.sha256(refreshToken);
        int consumed = datosAcceso.consumirRefresh(claims.securityVersion(), UUID.fromString(claims.sessionId()), tokenHash);
        if (consumed != 1) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token revocado o ya utilizado");
        Usuario usuario = usuarios.findById(claims.userId()).filter(Usuario::isActivo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario inactivo"));
        return sesionUsuarioService.emitir(usuario, claims.branchId(), claims.actorId());
    }

    @Transactional
    public void cerrarSesion(JwtUser principal) {
        datosAcceso.revocarSesion(UUID.fromString(principal.sessionId()), principal.userId());
    }

    @Transactional
    public void cambiarPassword(JwtUser principal, String actual, String nueva) {
        credencialesService.cambiarPassword(principal, actual, nueva);
    }

    public record TokenRespuesta(String accessToken, String refreshToken, String tokenType,
                                 long expiresIn, Long idSucursal, boolean debeCambiarPassword) { }
}
