package res.restaurante.restaurante.catalogo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import res.restaurante.restaurante.config.api.ArchivoEntrada;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.catalogo.entidad.FotoProducto;
import res.restaurante.restaurante.catalogo.repositorio.FotoProductoRepository;
import res.restaurante.restaurante.config.security.JwtUser;

import static org.mockito.Mockito.mock;

class FotoProductoServiceTest {
    private CatalogoService catalogo;
    private FotoProductoRepository fotos;
    private FotoProductoService servicio;
    private JwtUser actor;

    @BeforeEach
    void preparar() {
        catalogo = mock(CatalogoService.class);
        fotos = mock(FotoProductoRepository.class);
        servicio = new FotoProductoService(catalogo, fotos);
        actor = new JwtUser(4L, "cajera", "session", "session-id", 2L, 0L);
        when(fotos.findFirstByIdProductoAndVigenteTrue(9L)).thenReturn(Optional.empty());
        when(fotos.saveAndFlush(any(FotoProducto.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void aceptaPngValidadoYGuardaContenidoPrivado() throws Exception {
        BufferedImage image = new BufferedImage(2, 3, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        byte[] bytes = out.toByteArray();

        CatalogoDto.Foto result = servicio.guardar(actor, 2L, 9L,
                archivo(bytes));

        assertEquals("image/png", result.tipoContenido());
        assertEquals(2, result.ancho());
        assertEquals(3, result.alto());
        verify(fotos).saveAndFlush(any(FotoProducto.class));
    }

    @Test
    void rechazaBytesQueNoSeanUnaImagenSoportada() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> servicio.guardar(actor, 2L, 9L,
                        archivo("no es imagen".getBytes())));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(fotos, never()).saveAndFlush(any(FotoProducto.class));
    }

    private static ArchivoEntrada archivo(byte[] contenido) {
        return new ArchivoEntrada(contenido.length, new ByteArrayResource(contenido));
    }
}
