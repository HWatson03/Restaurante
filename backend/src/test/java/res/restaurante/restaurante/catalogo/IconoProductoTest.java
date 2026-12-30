package res.restaurante.restaurante.catalogo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.catalogo.entidad.ProductoCatalogo;
import res.restaurante.restaurante.config.security.JwtUser;

@ExtendWith(MockitoExtension.class)
class IconoProductoTest {
    @Mock ConsultaCatalogoService consultas;
    @InjectMocks CatalogoService catalogo;

    private final JwtUser actor = new JwtUser(4L, "operador", "session", "session-id", 2L, 0L);
    private ProductoCatalogo producto;

    @BeforeEach
    void preparar() {
        producto = new ProductoCatalogo(2L, 3L, 5L, "Agua", "Botella de 500 ml", "PRODUCTO", true, false);
    }

    @Test
    void cambiaSoloElIconoYRepetirLaAsignacionConservaLosDatos() {
        when(consultas.productoVigente(2L, 9L)).thenReturn(producto);

        catalogo.cambiarIconoProducto(actor, 2L, 9L, "mdi:bottle-soda-classic-outline");
        catalogo.cambiarIconoProducto(actor, 2L, 9L, "mdi:bottle-soda-classic-outline");

        assertEquals("mdi:bottle-soda-classic-outline", producto.getIcono());
        assertEquals("Agua", producto.getNombre());
        assertEquals("Botella de 500 ml", producto.getDescripcion());
        assertEquals(2L, producto.getIdSucursal());
        assertEquals(3L, producto.getIdCategoriaMenu());
        assertEquals(5L, producto.getIdUnidadBase());
        assertEquals("PRODUCTO", producto.getTipo());
        assertFalse(producto.isPermiteReposicion());
    }

    @Test
    void sinSeleccionRestauraElPredeterminado() {
        when(consultas.productoVigente(2L, 9L)).thenReturn(producto);
        producto.cambiarIcono("lucide:fish");
        catalogo.cambiarIconoProducto(actor, 2L, 9L, null);
        assertNull(producto.getIcono());
        assertNull(CatalogoService.validarIcono("  "));
    }

    @Test
    void admiteOpcionesAmpliadasDeDistintosGrupos() {
        for (String icono : java.util.List.of("lucide:cup-soda", "lucide:shrimp", "lucide:banana", "mdi:rice",
                "lucide:cake", "mdi:shaker-outline", "lucide:container", "lucide:soap-dispenser-droplet")) {
            assertEquals(icono, CatalogoService.validarIcono(icono));
        }
    }

    @Test
    void rechazaIconosFueraDelSelectorSinCambiarElExistente() {
        when(consultas.productoVigente(2L, 9L)).thenReturn(producto);
        producto.cambiarIcono("lucide:fish");

        var error = assertThrows(ResponseStatusException.class,
                () -> catalogo.cambiarIconoProducto(actor, 2L, 9L, "https://ejemplo.invalid/icono.svg"));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertEquals("lucide:fish", producto.getIcono());
    }

    @Test
    void exigePermisoAntesDeAccederAlProducto() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN))
                .when(consultas).autorizar(actor, 2L, "menu.editar", true);

        var error = assertThrows(ResponseStatusException.class,
                () -> catalogo.cambiarIconoProducto(actor, 2L, 9L, "lucide:fish"));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(consultas, never()).productoVigente(2L, 9L);
        assertNull(producto.getIcono());
    }

    @Test
    void unProductoDeOtraSucursalSeTrataComoInexistente() {
        when(consultas.productoVigente(7L, 9L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));

        var error = assertThrows(ResponseStatusException.class,
                () -> catalogo.cambiarIconoProducto(actor, 7L, 9L, "lucide:fish"));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(consultas).autorizar(actor, 7L, "menu.editar", true);
        assertNull(producto.getIcono());
    }
}
