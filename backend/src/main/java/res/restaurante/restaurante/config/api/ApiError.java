package res.restaurante.restaurante.config.api;

import java.time.Instant;
import java.util.Map;

/** Formato estable de errores de la API. */
public record ApiError(
        Instant timestamp,
        int status,
        String code,
        String message,
        String path,
        Map<String, String> fieldErrors) {
}
