package res.restaurante.restaurante.acceso;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class ApellidosValidosValidator implements ConstraintValidator<ApellidosValidos, PersonaDatos> {
    @Override
    public boolean isValid(PersonaDatos datos, ConstraintValidatorContext context) {
        if (datos == null || noVacio(datos.paterno()) || noVacio(datos.materno())) return true;
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate("Indique al menos un apellido")
                .addPropertyNode("paterno").addConstraintViolation();
        context.buildConstraintViolationWithTemplate("Indique al menos un apellido")
                .addPropertyNode("materno").addConstraintViolation();
        return false;
    }

    private static boolean noVacio(String valor) {
        return valor != null && !valor.isBlank();
    }
}
