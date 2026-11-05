package res.restaurante.restaurante.catalogo;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.catalogo.entidad.FotoProducto;
import res.restaurante.restaurante.catalogo.repositorio.FotoProductoRepository;
import res.restaurante.restaurante.config.security.JwtUser;

@Service
public class FotoProductoService {
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final long MAX_PIXELS = 20_000_000L;
    private final CatalogoService catalogo;
    private final FotoProductoRepository fotos;

    public FotoProductoService(CatalogoService catalogo, FotoProductoRepository fotos) {
        this.catalogo = catalogo; this.fotos = fotos;
    }

    @Transactional
    public CatalogoDto.Foto guardar(JwtUser actor, Long idSucursal, Long idProducto, MultipartFile archivo) {
        catalogo.autorizar(actor, idSucursal, "menu.editar", true);
        catalogo.productoVigente(idSucursal, idProducto);
        if (archivo == null || archivo.isEmpty() || archivo.getSize() > MAX_BYTES)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La imagen debe ocupar entre 1 byte y 5 MB");
        byte[] bytes;
        try { bytes = archivo.getBytes(); }
        catch (IOException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se pudo leer el archivo de imagen"); }
        ImagenValidada imagen = validarImagen(bytes);
        fotos.findFirstByIdProductoAndVigenteTrue(idProducto).ifPresent(actual -> {
            fotos.delete(actual); fotos.flush();
        });
        FotoProducto guardada = fotos.saveAndFlush(new FotoProducto(idProducto, bytes, UUID.randomUUID(),
                imagen.mime(), bytes.length, imagen.ancho(), imagen.alto()));
        return new CatalogoDto.Foto(guardada.getIdFotoProducto(), guardada.getTipoContenido(), guardada.getTamanoBytes(),
                guardada.getAncho(), guardada.getAlto());
    }

    @Transactional(readOnly = true)
    public FotoContenido obtener(JwtUser actor, Long idSucursal, Long idProducto) {
        catalogo.autorizar(actor, idSucursal, "menu.consultar", true);
        catalogo.productoVigente(idSucursal, idProducto);
        FotoProducto foto = fotos.findFirstByIdProductoAndVigenteTrue(idProducto)
                .orElseThrow(() -> CatalogoService.noEncontrado("El producto no tiene foto"));
        return new FotoContenido(foto.getTipoContenido(), foto.getContenido());
    }

    private static ImagenValidada validarImagen(byte[] bytes) {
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

    public record FotoContenido(String tipoContenido, byte[] contenido) { }
    private record ImagenValidada(String mime, int ancho, int alto) { }
}
