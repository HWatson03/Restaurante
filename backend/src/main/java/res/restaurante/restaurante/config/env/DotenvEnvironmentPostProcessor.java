package res.restaurante.restaurante.config.env;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/** Lee el .env del repositorio y lo añade a Spring sin exportar variables al sistema. */
public final class DotenvEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {
    private static final String SOURCE_NAME = "yapsRootDotenv";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Path file = buscarEnv(Path.of(System.getProperty("user.dir", ".")).toAbsolutePath().normalize());
        if (file == null) return;
        try {
            Map<String, Object> values = new LinkedHashMap<>();
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) parse(line, values);
            environment.getPropertySources().remove(SOURCE_NAME);
            environment.getPropertySources().addFirst(new MapPropertySource(SOURCE_NAME, values));
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo leer el .env de la raíz del proyecto", e);
        }
    }

    private static Path buscarEnv(Path directory) {
        for (Path current = directory; current != null; current = current.getParent()) {
            Path candidate = current.resolve(".env");
            if (Files.isRegularFile(candidate)) return candidate;
        }
        return null;
    }

    private static void parse(String source, Map<String, Object> values) {
        String line = source.trim();
        if (line.isEmpty() || line.startsWith("#")) return;
        if (line.startsWith("export ")) line = line.substring(7).trim();
        int delimiter = line.indexOf('=');
        if (delimiter < 1) return;
        String name = line.substring(0, delimiter).trim();
        if (!name.matches("[A-Za-z_][A-Za-z0-9_]*")) return;
        String value = line.substring(delimiter + 1).trim();
        if (value.length() >= 2 && ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'")))) {
            value = value.substring(1, value.length() - 1);
        } else {
            int comment = value.indexOf(" #");
            if (comment >= 0) value = value.substring(0, comment).stripTrailing();
        }
        values.put(name, value);
    }

    @Override public int getOrder() { return Ordered.HIGHEST_PRECEDENCE; }
}
