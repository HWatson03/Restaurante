package res.restaurante.restaurante.acceso;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import res.restaurante.restaurante.config.security.JwtUser;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AutenticacionService autenticacion;

    public AuthController(AutenticacionService autenticacion) {
        this.autenticacion = autenticacion;
    }

    @PostMapping("/initial-admin")
    public AutenticacionService.TokenRespuesta crearAdministrador(@Valid @RequestBody AdminInicialRequest request) {
        return autenticacion.crearAdministradorInicial(request.nombreUsuario(), request.persona(), request.password(), request.nombreSucursal());
    }

    @GetMapping("/initial-admin/status")
    public InitialAdminStatus estadoAdministradorInicial() {
        return new InitialAdminStatus(autenticacion.permiteAdministradorInicial());
    }

    @PostMapping("/login")
    public AutenticacionService.TokenRespuesta login(@Valid @RequestBody LoginRequest request) {
        return autenticacion.iniciarSesion(request.nombreUsuario(), request.password());
    }

    @PostMapping("/refresh")
    public AutenticacionService.TokenRespuesta refresh(@Valid @RequestBody RefreshRequest request) {
        return autenticacion.renovar(request.refreshToken());
    }

    @PostMapping("/logout")
    public void logout(Authentication authentication) {
        autenticacion.cerrarSesion(principal(authentication));
    }

    /** Entrar como otro usuario sin contraseña. Solo el jefe del sistema; la sesión queda registrada. */
    @PostMapping("/suplantacion")
    public AutenticacionService.TokenRespuesta suplantar(Authentication authentication, @Valid @RequestBody SuplantacionRequest request) {
        return autenticacion.suplantar(principal(authentication), request.idUsuario(), request.idSucursal());
    }

    public record SuplantacionRequest(@NotNull Long idUsuario, @NotNull Long idSucursal) {}

    @PostMapping("/password")
    public void cambiarPassword(Authentication authentication, @Valid @RequestBody CambiarPasswordRequest request) {
        autenticacion.cambiarPassword(principal(authentication), request.passwordActual(), request.passwordNueva());
    }

    private static JwtUser principal(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof JwtUser user))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return user;
    }

    public record AdminInicialRequest(@NotBlank @Size(max = 80) String nombreUsuario,
                                      @NotNull @Valid PersonaDatos persona,
                                      @NotBlank @Size(min = 12, max = 72) String password,
                                      @NotBlank @Size(max = 120) String nombreSucursal) {
    }

    public record InitialAdminStatus(boolean disponible) {}

    public record LoginRequest(@NotBlank String nombreUsuario, @NotBlank String password) {
    }

    public record RefreshRequest(@NotBlank String refreshToken) {
    }

    public record CambiarPasswordRequest(@NotBlank String passwordActual,
                                         @NotBlank @Size(min = 12, max = 72) String passwordNueva) {
    }
}
