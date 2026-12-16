package res.restaurante.restaurante.acceso;

import java.time.LocalDate;
import java.util.Locale;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Datos personales que se guardan separados de las credenciales de acceso. */
@ApellidosValidos
public record PersonaDatos(
        @NotBlank @Size(max = 30) @Pattern(regexp = "^[0-9]+(-[0-9]+)*$", message = "El CI solo puede contener dígitos y guiones") String ci,
        @NotBlank @Size(max = 120) @Pattern(regexp = "^[\\p{L}]+(?: [\\p{L}]+)*$", message = "Ingrese nombres usando solo letras y espacios") String nombres,
        @Size(max = 80) String paterno,
        @Size(max = 80) String materno,
        @Size(max = 160) @Pattern(regexp = "(?:|.+@gmail\\.com)", message = "El correo debe terminar en @gmail.com") String email,
        @Size(max = 40) @Pattern(regexp = "^(?:|[0-9]{8,40})$", message = "El teléfono debe estar vacío o contener entre 8 y 40 dígitos") String telefono,
        @Size(max = 300) String direccion,
        @FechaNacimientoValida LocalDate fecNacimiento,
        @Size(max = 30) String tipoSexo) {

    public PersonaDatos {
        ci = recortar(ci);
        nombres = nombres == null ? null : nombres.trim().replaceAll(" +", " ");
        paterno = recortar(paterno);
        materno = recortar(materno);
        email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
        telefono = recortar(telefono);
        direccion = recortar(direccion);
        tipoSexo = recortar(tipoSexo);
    }

    private static String recortar(String valor) {
        return valor == null ? null : valor.trim();
    }
}
