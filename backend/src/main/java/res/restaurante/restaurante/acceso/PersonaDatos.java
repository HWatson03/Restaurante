package res.restaurante.restaurante.acceso;

import java.time.LocalDate;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

/** Datos personales que se guardan separados de las credenciales de acceso. */
public record PersonaDatos(
        @NotBlank @Size(max = 30) String ci,
        @NotBlank @Size(max = 120) String nombres,
        @Size(max = 80) String paterno,
        @Size(max = 80) String materno,
        @Email @Size(max = 160) String email,
        @Size(max = 40) String telefono,
        @Size(max = 300) String direccion,
        @Past LocalDate fecNacimiento,
        @Size(max = 30) String tipoSexo) {
}
