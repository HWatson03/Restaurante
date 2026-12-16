package res.restaurante.restaurante.acceso;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = FechaNacimientoValidaValidator.class)
public @interface FechaNacimientoValida {
    String message() default "La fecha de nacimiento debe estar entre hoy y hace 90 años";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
