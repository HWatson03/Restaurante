package res.restaurante.restaurante.config.api;

import java.io.IOException;
import java.io.InputStream;
import org.springframework.core.io.InputStreamSource;

/** Permite comprobar el tamaño y los permisos antes de abrir el archivo. */
public record ArchivoEntrada(long tamano, InputStreamSource fuente) {
    public InputStream abrir() throws IOException {
        return fuente.getInputStream();
    }

    public byte[] leer() throws IOException {
        try (var entrada = abrir()) {
            return entrada.readAllBytes();
        }
    }
}
