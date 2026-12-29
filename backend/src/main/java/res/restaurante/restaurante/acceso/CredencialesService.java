package res.restaurante.restaurante.acceso;

import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.acceso.entidad.Usuario;
import res.restaurante.restaurante.acceso.repositorio.UsuarioRepository;
import res.restaurante.restaurante.acceso.repositorio.AccesoRepository;
import res.restaurante.restaurante.config.security.JwtUser;

@Service
@RequiredArgsConstructor
class CredencialesService {
    private final UsuarioRepository usuarios;
    private final AccesoRepository datosAcceso;
    private final PasswordEncoder passwordEncoder;

    void cambiarPassword(JwtUser principal, String actual, String nueva) {
        validarLongitudBCrypt(nueva);
        Usuario usuario = usuarios.findById(principal.userId()).filter(Usuario::isActivo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (!passwordEncoder.matches(actual, usuario.getPasswordHash()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña actual no coincide");
        usuario.actualizarPassword(passwordEncoder.encode(nueva));
        datosAcceso.revocarSesionesUsuario(usuario.getIdUsuario(), principal.userId());
        datosAcceso.registrarEvento(usuario.getIdUsuario(), usuario.getIdUsuario(), null, "PASSWORD_CAMBIADO", "{}");
    }

    static void validarLongitudBCrypt(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña no puede superar 72 bytes UTF-8");
    }
}
