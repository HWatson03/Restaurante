package res.restaurante.restaurante.catalogo;

import java.io.IOException;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import res.restaurante.restaurante.config.api.ArchivoEntrada;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.catalogo.entidad.FotoProducto;
import res.restaurante.restaurante.catalogo.repositorio.FotoProductoRepository;
import res.restaurante.restaurante.config.security.JwtUser;

@Service
public class FotoProductoService {
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private final CatalogoService catalogo;
    private final FotoProductoRepository fotos;

    public FotoProductoService(CatalogoService catalogo, FotoProductoRepository fotos) {
        this.catalogo = catalogo; this.fotos = fotos;
    }

    @Transactional
    public CatalogoDto.Foto guardar(JwtUser actor, Long idSucursal, Long idProducto, ArchivoEntrada archivo) {
        catalogo.autorizar(actor, idSucursal, "menu.editar", true);
        catalogo.productoVigente(idSucursal, idProducto);
        if (archivo == null || archivo.tamano() <= 0 || archivo.tamano() > MAX_BYTES)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La imagen debe ocupar entre 1 byte y 5 MB");
        byte[] bytes;
        try { bytes = archivo.leer(); }
        catch (IOException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se pudo leer el archivo de imagen"); }
        var imagen = ProcesadorFotoProducto.validarImagen(bytes);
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

    public record FotoContenido(String tipoContenido, byte[] contenido) { }
}
