package res.restaurante.restaurante.acceso;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import res.restaurante.restaurante.acceso.entidad.Usuario;

/** DTOs de solicitud y respuesta del módulo de usuarios, roles, sucursales y permisos. */
public final class AccesoDto {
    private AccesoDto() { }

    /* ---------- Solicitudes ---------- */

    public record CrearUsuario(
            @NotBlank @Size(max = 80) String nombreUsuario,
            Long idPersona,
            @Valid PersonaDatos persona,
            @NotBlank @Size(min = 12, max = 72) String passwordTemporal,
            @NotNull Long idSucursal,
            @NotNull Long idRol) {
    }

    public record CrearRol(
            @NotBlank @Size(max = 80) String nombre,
            @Size(max = 240) String descripcion,
            @NotNull Set<String> permisos) {
    }

    public record EditarRol(
            @NotBlank @Size(max = 80) String nombre,
            @Size(max = 240) String descripcion) {
    }

    public record PermisosRol(@NotNull Set<String> permisos) { }
    public record EstadoUsuario(@NotNull Boolean activo) { }
    public record PasswordTemporal(@NotBlank @Size(min = 12, max = 72) String passwordTemporal) { }
    public record AsignarSucursal(@NotNull Long idSucursal, @NotNull Long idRol) { }
    public record CambiarRol(@NotNull Long idRol) { }
    public record CrearSucursal(@NotBlank @Size(max = 120) String nombre) { }

    /* ---------- Respuestas ---------- */

    public record Identidad(Long idUsuario, String nombreUsuario, Long idSucursal, Set<String> permisos) { }

    public record UsuarioRespuesta(
            Long idUsuario,
            String nombreUsuario,
            String nombreCompleto,
            PersonaRespuesta persona,
            boolean activo) {

        public static UsuarioRespuesta desde(Usuario usuario) {
            var persona = usuario.getPersona();
            var vistaPersona = new PersonaRespuesta(
                    persona.getIdPersona(),
                    persona.getCi(),
                    persona.getNombres(),
                    persona.getPaterno(),
                    persona.getMaterno(),
                    persona.getEmail(),
                    persona.getTelefono(),
                    persona.getDireccion(),
                    persona.getFecNacimiento(),
                    persona.getTipoSexo());
            return new UsuarioRespuesta(
                    usuario.getIdUsuario(),
                    usuario.getNombreUsuario(),
                    persona.getNombreCompleto(),
                    vistaPersona,
                    usuario.isActivo());
        }
    }

    public record PersonaRespuesta(
            Long idPersona,
            String ci,
            String nombres,
            String paterno,
            String materno,
            String email,
            String telefono,
            String direccion,
            LocalDate fecNacimiento,
            String tipoSexo) {
    }

    public record RolRespuesta(Long idRol, String nombre, String descripcion, Set<String> permisos, boolean protegido) { }
    public record SucursalRespuesta(Long idSucursal, String nombre, boolean activa) { }

    public record AsignacionSucursalVista(
            Long idSucursal,
            String nombreSucursal,
            Long idRol,
            String nombreRol,
            boolean operativa,
            boolean activa) {
    }

    public record PermisoVista(String modulo, String nombre, String codigo, String descripcion) { }

    public record PermisoEfectivoVista(
            String modulo,
            String nombre,
            String codigo,
            String descripcion,
            boolean concedidoPorRol,
            String excepcion,
            boolean efectivo,
            String origen) {
    }

    public record DetallePermisosUsuario(
            Long idUsuario,
            Long idSucursal,
            Long idRol,
            String nombreRol,
            List<PermisoEfectivoVista> permisos) {
    }
}
