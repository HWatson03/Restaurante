package res.restaurante.restaurante.catalogo;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;


final class ProcesadorFotoProducto {
    private ProcesadorFotoProducto() {}

    private static final long MAX_PIXELS = 20_000_000L;
    record ImagenValidada(String mime, int ancho, int alto) { }
    static ImagenValidada validarImagen(byte[] bytes) {
        try (ImageInputStream stream = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (stream == null) throw new IOException("Formato inválido");
            Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw new IOException("Formato no soportado");
            ImageReader reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                String format = reader.getFormatName().toLowerCase(java.util.Locale.ROOT);
                String mime = switch (format) { case "jpeg", "jpg" -> "image/jpeg"; case "png" -> "image/png"; default -> null; };
                if (mime == null) throw new IOException("Solo se acepta JPEG o PNG");
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > 10000 || height > 10000 || (long) width * height > MAX_PIXELS)
                    throw new IOException("Dimensiones máximas: 10000 por lado y 20 megapíxeles");
                if (reader.read(0) == null) throw new IOException("Imagen dañada");
                return new ImagenValidada(mime, width, height);
            } finally { reader.dispose(); }
        } catch (IOException | RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Imagen inválida: " + e.getMessage());
        }
    }
}
