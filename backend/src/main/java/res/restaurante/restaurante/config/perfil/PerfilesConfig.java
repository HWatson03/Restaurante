package res.restaurante.restaurante.config.perfil;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Punto común para capacidades opcionales activadas por perfil. */
@Configuration
public class PerfilesConfig {
    @Configuration
    @Profile("desarrollo")
    static class Desarrollo {
        // El perfil se declara para permitir overrides locales sin versionar secretos.
    }

    @Configuration
    @Profile("produccion")
    static class Produccion {
        // La configuración productiva se valida gradualmente por etapa.
    }
}
