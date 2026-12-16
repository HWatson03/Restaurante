package res.restaurante.restaurante.acceso;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.acceso.entidad.Sucursal;
import res.restaurante.restaurante.acceso.entidad.Persona;
import res.restaurante.restaurante.acceso.entidad.Usuario;
import res.restaurante.restaurante.acceso.repositorio.PersonaRepository;
import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.acceso.repositorio.UsuarioRepository;
import res.restaurante.restaurante.acceso.repositorio.AccesoRepository;
import res.restaurante.restaurante.config.security.JwtService;
import res.restaurante.restaurante.config.security.JwtUser;

@Service
public class AutenticacionService {
    /** Nombre del rol único e irrevocable del titular del sistema (ver migración V13). */
    public static final String ROL_JEFE_SISTEMA = "Jefe del sistema";
    private final UsuarioRepository usuarios;
    private final PersonaRepository personas;
    private final SucursalRepository sucursales;
    private final AccesoRepository datosAcceso;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwt;
    private final AccesoService acceso;

    public AutenticacionService(UsuarioRepository usuarios, PersonaRepository personas,
                                SucursalRepository sucursales, AccesoRepository datosAcceso,
                                PasswordEncoder passwordEncoder, JwtService jwt, AccesoService acceso) {
        this.usuarios = usuarios;
        this.personas = personas;
        this.sucursales = sucursales;
        this.datosAcceso = datosAcceso;
        this.passwordEncoder = passwordEncoder;
        this.jwt = jwt;
        this.acceso = acceso;
    }

    @Transactional(readOnly = true)
    public boolean permiteAdministradorInicial() {
        return datosAcceso.contarUsuarios() == 0;
    }

    @Transactional
    public TokenRespuesta crearAdministradorInicial(String nombreUsuario, PersonaDatos datosPersona,
                                                     String password, String nombreSucursal) {
        datosAcceso.bloquearCambiosAdministradores();
        if (datosAcceso.contarUsuarios() > 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "La instalación ya tiene usuarios");
        Sucursal sucursal = sucursales.save(new Sucursal(nombreSucursal.trim()));
        validarLongitudBCrypt(password);
        Persona persona = obtenerOCrearPersona(datosPersona);
        Usuario admin = usuarios.save(new Usuario(nombreUsuario.trim(), persona, passwordEncoder.encode(password), false));
        // El primer usuario de la instalación es el jefe del sistema (rol único e irrevocable).
        Long rolId = datosAcceso.buscarIdRolActivo(ROL_JEFE_SISTEMA);
        if (rolId == null) throw new IllegalStateException("No existe el rol " + ROL_JEFE_SISTEMA);
        datosAcceso.crearAsignacion(admin.getIdUsuario(), sucursal.getIdSucursal(), rolId, true, admin.getIdUsuario());
        datosAcceso.registrarEvento(admin.getIdUsuario(), admin.getIdUsuario(), sucursal.getIdSucursal(), "ADMIN_INICIAL_CREADO", "{}");
        return emitir(admin, sucursal.getIdSucursal(), null);
    }

    private Persona obtenerOCrearPersona(PersonaDatos datos) {
        return personas.findByCiIgnoreCase(datos.ci().trim()).orElseGet(() -> personas.save(new Persona(
                datos.ci(), datos.nombres(), datos.paterno(), datos.materno(), datos.email(), datos.telefono(),
                datos.direccion(), datos.fecNacimiento(), datos.tipoSexo())));
    }

    @Transactional
    public TokenRespuesta iniciarSesion(String nombreUsuario, String password) {
        Usuario usuario = usuarios.findByNombreUsuario(nombreUsuario.trim())
                .filter(Usuario::isActivo)
                .filter(u -> passwordEncoder.matches(password, u.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario o contraseña incorrectos"));
        Long sucursal = datosAcceso.buscarSucursalOperativa(usuario.getIdUsuario()).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "El usuario no tiene sucursal operativa asignada"));
        return emitir(usuario, sucursal, null);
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
        return emitir(destino, idSucursal, actor.userId());
    }

    @Transactional
    public TokenRespuesta renovar(String refreshToken) {
        JwtUser claims;
        try { claims = jwt.parseRefreshToken(refreshToken); }
        catch (RuntimeException ex) { throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token inválido"); }
        String tokenHash = sha256(refreshToken);
        int consumed = datosAcceso.consumirRefresh(claims.securityVersion(), UUID.fromString(claims.sessionId()), tokenHash);
        if (consumed != 1) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token revocado o ya utilizado");
        Usuario usuario = usuarios.findById(claims.userId()).filter(Usuario::isActivo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario inactivo"));
        return emitir(usuario, claims.branchId(), claims.actorId());
    }

    @Transactional
    public void cerrarSesion(JwtUser principal) {
        datosAcceso.revocarSesion(UUID.fromString(principal.sessionId()), principal.userId());
    }

    @Transactional
    public void cambiarPassword(JwtUser principal, String actual, String nueva) {
        validarLongitudBCrypt(nueva);
        Usuario usuario = usuarios.findById(principal.userId()).filter(Usuario::isActivo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (!passwordEncoder.matches(actual, usuario.getPasswordHash()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña actual no coincide");
        usuario.actualizarPassword(passwordEncoder.encode(nueva));
        datosAcceso.revocarSesionesUsuario(usuario.getIdUsuario(), principal.userId());
        datosAcceso.registrarEvento(usuario.getIdUsuario(), usuario.getIdUsuario(), null, "PASSWORD_CAMBIADO", "{}");
    }

    private TokenRespuesta emitir(Usuario usuario, Long sucursal, Long actorId) {
        UUID sessionId = UUID.randomUUID();
        Instant now = Instant.now();
        String refresh = jwt.createRefreshToken(usuario.getIdUsuario(), usuario.getNombreUsuario(), "session", sessionId,
                sucursal, usuario.getVersionSeguridad(), actorId);
        String access = jwt.createAccessToken(usuario.getIdUsuario(), usuario.getNombreUsuario(), "session", sessionId,
                sucursal, usuario.getVersionSeguridad(), actorId);
        datosAcceso.crearSesion(sessionId, usuario.getIdUsuario(), sha256(refresh), now, now,
                now.plusMillis(jwt.refreshExpirationMs()));
        long accessExpiresIn = (jwt.accessExpirationMs() + 999) / 1000;
        return new TokenRespuesta(access, refresh, "Bearer", accessExpiresIn, sucursal, usuario.isDebeCambiarPassword());
    }

    private static String sha256(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    private static void validarLongitudBCrypt(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña no puede superar 72 bytes UTF-8");
    }

    public record TokenRespuesta(String accessToken, String refreshToken, String tokenType,
                                 long expiresIn, Long idSucursal, boolean debeCambiarPassword) { }
}
