package res.restaurante.restaurante.config.logo;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class ProcesadorLogo {
    private ProcesadorLogo() {}

    static Imagen validar(byte[] bytes) {
        try (ImageInputStream stream = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (stream == null) throw new IOException();
            Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw new IOException();
            ImageReader reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                String formato = reader.getFormatName().toLowerCase(java.util.Locale.ROOT);
                String mime = switch (formato) { case "jpeg", "jpg" -> "image/jpeg"; case "png" -> "image/png"; default -> null; };
                int ancho = reader.getWidth(0), alto = reader.getHeight(0);
                if (mime == null || ancho < 1 || alto < 1 || ancho > 10000 || alto > 10000 || (long) ancho * alto > 20_000_000 || reader.read(0) == null) throw new IOException();
                return new Imagen(mime, ancho, alto);
            } finally { reader.dispose(); }
        } catch (IOException | RuntimeException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El archivo debe ser una imagen PNG o JPEG válida"); }
    }
    record Imagen(String mime, int ancho, int alto) { }
}
