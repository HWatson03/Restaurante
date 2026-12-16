package res.restaurante.restaurante.acceso;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PersonaDatosValidationTest {
    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void iniciar() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void cerrar() {
        factory.close();
    }

    @Test
    void validaCorreoYApellidos() {
        assertTrue(errores(persona(" persona@GMAIL.com ", "Pérez", "" )).isEmpty());
        Set<String> errores = errores(persona("persona@outlook.com", " ", " "));
        assertTrue(errores.contains("email"));
        assertTrue(errores.contains("paterno"));
        assertTrue(errores.contains("materno"));
    }

    @Test
    void validaCiNombresYTelefono() {
        assertTrue(errores(persona("", "López", "Díaz")).isEmpty());
        assertTrue(errores(personaCon("123-45", "María José", "12345678")).isEmpty());
        assertTrue(errores(personaCon("-123", "María José", "12345678")).contains("ci"));
        assertTrue(errores(personaCon("1234567890123456789012345678901", "María José", "12345678")).contains("ci"));
        assertTrue(errores(personaCon("12A", "María José", "12345678")).contains("ci"));
        assertTrue(errores(personaCon("123", "María-José", "12345678")).contains("nombres"));
        assertTrue(errores(personaCon("123", "María José", "1234567")).contains("telefono"));
        assertFalse(errores(personaCon("123", "María José", "")).contains("telefono"));
        assertFalse(errores(personaCon("123", "María José", "12345678")).contains("telefono"));
    }

    @Test
    void fechaDebeEstarDentroDeLosUltimosNoventaAnios() {
        assertTrue(errores(personaConFecha(LocalDate.now().plusDays(1))).contains("fecNacimiento"));
        assertTrue(errores(personaConFecha(LocalDate.now().minusYears(90).minusDays(1))).contains("fecNacimiento"));
        assertFalse(errores(personaConFecha(LocalDate.now().minusYears(90))).contains("fecNacimiento"));
    }

    private static PersonaDatos persona(String email, String paterno, String materno) {
        return new PersonaDatos("123", "María José", paterno, materno, email, null, null, null, null);
    }

    private static PersonaDatos personaCon(String ci, String nombres, String telefono) {
        return new PersonaDatos(ci, nombres, "Pérez", null, "", telefono, null, null, null);
    }

    private static PersonaDatos personaConFecha(LocalDate fecha) {
        return new PersonaDatos("123", "María", "Pérez", null, null, null, null, fecha, null);
    }

    private static Set<String> errores(PersonaDatos datos) {
        return validator.validate(datos).stream()
                .map(error -> error.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }
}
