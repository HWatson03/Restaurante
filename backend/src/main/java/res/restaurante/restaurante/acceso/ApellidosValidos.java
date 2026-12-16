package res.restaurante.restaurante.acceso;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ApellidosValidosValidator.class)
public @interface ApellidosValidos {
    String message() default "Indique al menos un apellido";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
