package res.restaurante.restaurante.config.logo;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import res.restaurante.restaurante.config.api.IdempotenciaApi;

@Service
public class LogoRestauranteService {
    private static final long MAX_BYTES = 2L * 1024 * 1024;
    private final LogoRestauranteRepository logos;
    public LogoRestauranteService(LogoRestauranteRepository logos) { this.logos = logos; }

    @Transactional(readOnly = true)
    public Contenido obtener() {
        LogoRestaurante logo = logos.findFirstBySingletonTrue().filter(LogoRestaurante::isVisible).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No hay logo configurado"));
        return new Contenido(logo.getTipoContenido(), logo.getContenido());
    }

    @Transactional
    public void guardar(MultipartFile archivo, String clave) {
        String key = clave(clave);
        if (archivo == null || archivo.isEmpty() || archivo.getSize() > MAX_BYTES)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El logo debe ocupar entre 1 byte y 2 MB");
        byte[] bytes;
        try { bytes = archivo.getBytes(); }
        catch (IOException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se pudo leer el logo"); }
        Imagen imagen = validar(bytes);
        String huella = hash(bytes);
        LogoRestaurante actual = logos.findFirstBySingletonTrue().orElse(null);
        if (actual != null && actual.getClaveIdempotencia().equals(key)) {
            if (!actual.getHuellaIdempotencia().equals(huella)) throw new ResponseStatusException(HttpStatus.CONFLICT, "La clave idempotente ya se usó con otro contenido");
            return;
        }
        if (actual == null) logos.save(new LogoRestaurante(bytes, imagen.mime, imagen.ancho, imagen.alto, key, huella));
        else actual.reemplazar(bytes, imagen.mime, imagen.ancho, imagen.alto, key, huella);
    }

    @Transactional
    public void eliminar(String clave) {
        String key = clave(clave);
        LogoRestaurante actual = logos.findFirstBySingletonTrue().orElse(null);
        String huella = hash("eliminar-logo".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        if (actual == null) return;
        if (actual.getClaveIdempotencia().equals(key)) {
            if (!actual.getHuellaIdempotencia().equals(huella)) throw new ResponseStatusException(HttpStatus.CONFLICT, "La clave idempotente ya se usó con otro contenido");
            return;
        }
        actual.marcarEliminacion(key, huella);
    }

    private static String clave(String valor) {
        try { return IdempotenciaApi.validar(valor); }
        catch (IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage()); }
    }
    private static String hash(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private static Imagen validar(byte[] bytes) {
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
    private record Imagen(String mime, int ancho, int alto) { }
    public record Contenido(String tipoContenido, byte[] bytes) { }
}
