package res.restaurante.restaurante.acceso;

import java.time.LocalDate;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class FechaNacimientoValidaValidator implements ConstraintValidator<FechaNacimientoValida, LocalDate> {
    @Override
    public boolean isValid(LocalDate fecha, ConstraintValidatorContext context) {
        if (fecha == null) return true;
        LocalDate hoy = LocalDate.now();
        return !fecha.isAfter(hoy) && !fecha.isBefore(hoy.minusYears(90));
    }
}
