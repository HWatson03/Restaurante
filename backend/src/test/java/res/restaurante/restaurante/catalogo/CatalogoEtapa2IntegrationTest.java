package res.restaurante.restaurante.catalogo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.config.security.JwtUser;

@SpringBootTest
class CatalogoEtapa2IntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired CatalogoService catalogo;
    @Autowired RecetaService recetas;

    @Test
    @Transactional
    void cambiosDePrecioConservanHistorialYRecetaCreaVersionInmutable() {
        Fixture f = fixture();
        catalogo.cambiarPrecio(f.actor(), f.branchId(), f.productId(), f.variantId(),
                new CatalogoDto.PrecioSolicitud("SALON", new BigDecimal("25.00")));
        catalogo.cambiarPrecio(f.actor(), f.branchId(), f.productId(), f.variantId(),
                new CatalogoDto.PrecioSolicitud("SALON", new BigDecimal("30.50")));

        List<CatalogoDto.Precio> precios = catalogo.historialPrecios(f.actor(), f.branchId(), f.productId(), f.variantId());
        assertEquals(2, precios.size());
        assertEquals(0, new BigDecimal("30.50").compareTo(precios.get(0).importe()));
        assertTrue(precios.get(0).vigenteHasta() == null);
        assertEquals(0, new BigDecimal("25.00").compareTo(precios.get(1).importe()));
        assertTrue(precios.get(1).vigenteHasta() != null);

        CatalogoDto.Receta v1 = recetas.crearVersion(f.actor(), f.branchId(), f.productId(),
                new CatalogoDto.RecetaSolicitud(f.variantId(), "Preparación inicial",
                        List.of(new CatalogoDto.ComponenteSolicitud(f.ingredientId(), new BigDecimal("0.250000")))));
        CatalogoDto.Receta v2 = recetas.crearVersion(f.actor(), f.branchId(), f.productId(),
                new CatalogoDto.RecetaSolicitud(f.variantId(), "Preparación ajustada",
                        List.of(new CatalogoDto.ComponenteSolicitud(f.ingredientId(), new BigDecimal("0.300000")))));

        assertEquals(1, v1.numeroVersion());
        assertEquals(2, v2.numeroVersion());
        List<CatalogoDto.Receta> historial = recetas.historial(f.actor(), f.branchId(), f.productId(), f.variantId());
        assertEquals(List.of(2, 1), historial.stream().map(CatalogoDto.Receta::numeroVersion).toList());
        assertEquals(0, new BigDecimal("0.250000").compareTo(historial.get(1).componentes().get(0).cantidad()));
        assertEquals(0, new BigDecimal("0.300000").compareTo(historial.get(0).componentes().get(0).cantidad()));
    }

    @Test
    @Transactional
    void agotadoEsIndependienteDelStockYSeAplicaAlProductoYVariante() {
        Fixture f = fixture();
        jdbc.update("INSERT INTO disponibilidad_menu(id_producto,agotado,motivo,id_actualizado_por) VALUES (?,false,'',?)",
                f.productId(), f.actor().userId());
        jdbc.update("INSERT INTO disponibilidad_menu(id_variante_producto,agotado,motivo,id_actualizado_por) VALUES (?,false,'',?)",
                f.variantId(), f.actor().userId());
        catalogo.cambiarAgotadoProducto(f.actor(), f.branchId(), f.productId(),
                new CatalogoDto.DisponibilidadSolicitud(true, "Pausa manual"));
        catalogo.cambiarAgotadoVariante(f.actor(), f.branchId(), f.productId(), f.variantId(),
                new CatalogoDto.DisponibilidadSolicitud(true, "Variante temporalmente agotada"));

        assertTrue(catalogo.producto(f.actor(), f.branchId(), f.productId()).agotado());
        assertTrue(catalogo.producto(f.actor(), f.branchId(), f.productId()).variantes().get(0).agotado());
        assertTrue(jdbc.queryForObject("SELECT agotado FROM disponibilidad_menu WHERE id_producto=?", Boolean.class, f.productId()));
        assertTrue(jdbc.queryForObject("SELECT agotado FROM disponibilidad_menu WHERE id_variante_producto=?", Boolean.class, f.variantId()));
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> catalogo.validarDisponibleParaVenta(f.branchId(), f.productId(), f.variantId()));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
    }

    @Test
    @Transactional
    void platoSinRecetaSeCreaConPrecioDeSalonYDeliveryEnUnaOperacion() {
        Fixture f = fixture();
        String nombre = "Plato sin receta " + UUID.randomUUID();
        CatalogoDto.Producto creado = catalogo.crearProductoConPrecios(f.actor(),
                new CatalogoDto.ProductoSolicitud(f.branchId(), null, null, nombre, null, "PLATO", false, false),
                new BigDecimal("18.00"), new BigDecimal("22.50"));

        assertEquals(1, creado.variantes().size());
        CatalogoDto.Variante variante = creado.variantes().get(0);
        assertEquals(0, new BigDecimal("18.00").compareTo(variante.precioSalon()));
        assertEquals(0, new BigDecimal("22.50").compareTo(variante.precioDelivery()));
        assertTrue(recetas.historial(f.actor(), f.branchId(), creado.idProducto(), variante.idVarianteProducto()).isEmpty());
    }

    @Test
    @Transactional
    void platoSinRecetaSinPrecioSeCreaComoAntesYDeliveryRequiereSalon() {
        Fixture f = fixture();
        CatalogoDto.Producto sinPrecio = catalogo.crearProductoConPrecios(f.actor(),
                new CatalogoDto.ProductoSolicitud(f.branchId(), null, null, "Plato sin precio " + UUID.randomUUID(), null, "PLATO", false, false),
                null, null);
        assertTrue(sinPrecio.variantes().isEmpty());

        assertThrows(ResponseStatusException.class, () -> catalogo.crearProductoConPrecios(f.actor(),
                new CatalogoDto.ProductoSolicitud(f.branchId(), null, null, "Plato solo delivery " + UUID.randomUUID(), null, "PLATO", false, false),
                null, new BigDecimal("10.00")));
    }

    @Test
    @Transactional
    void insumoNoRecibePrecioDeMenu() {
        Fixture f = fixture();
        assertThrows(ResponseStatusException.class, () -> catalogo.crearProductoConPrecios(f.actor(),
                new CatalogoDto.ProductoSolicitud(f.branchId(), null, null, "Insumo " + UUID.randomUUID(), null, "INSUMO", false, false),
                new BigDecimal("5.00"), null));
    }

    private Fixture fixture() {
        String suffix = UUID.randomUUID().toString();
        Long personaId = jdbc.queryForObject("INSERT INTO personas(nombres) VALUES (?) RETURNING id_persona",
                Long.class, "Prueba catálogo");
        Long userId = jdbc.queryForObject("INSERT INTO usuarios(nombre_usuario,id_persona,password_hash) VALUES (?,?,?) RETURNING id_usuario",
                Long.class, "catalog-test-" + suffix, personaId, "hash-no-utilizable");
        Long branchId = jdbc.queryForObject("INSERT INTO sucursales(nombre) VALUES (?) RETURNING id_sucursal",
                Long.class, "Sucursal catálogo " + suffix);
        Long adminRole = jdbc.queryForObject("SELECT id_rol FROM roles WHERE nombre='Administrador'", Long.class);
        jdbc.update("INSERT INTO asignaciones_usuario_sucursal(id_usuario,id_sucursal,id_rol,es_sucursal_operativa) VALUES (?,?,?,true)", userId, branchId, adminRole);
        Long unitId = jdbc.queryForObject("INSERT INTO unidades_medida(id_sucursal,nombre,simbolo,tipo,escala) VALUES (?, 'Gramo', 'g', 'MASA', 0) RETURNING id_unidad_medida", Long.class, branchId);
        Long ingredientId = jdbc.queryForObject("INSERT INTO productos_catalogo(id_sucursal,id_unidad_base,nombre,tipo) VALUES (?,?,?,'INSUMO') RETURNING id_producto", Long.class, branchId, unitId, "Ingrediente " + suffix);
        Long productId = jdbc.queryForObject("INSERT INTO productos_catalogo(id_sucursal,nombre,tipo) VALUES (?,?, 'PLATO') RETURNING id_producto", Long.class, branchId, "Plato " + suffix);
        Long variantId = jdbc.queryForObject("INSERT INTO variantes_producto(id_producto,nombre) VALUES (?, 'Regular') RETURNING id_variante_producto", Long.class, productId);
        return new Fixture(userId, branchId, productId, ingredientId, variantId,
                new JwtUser(userId, "catalog-test", "session", "session-id", branchId, 0));
    }

    private record Fixture(Long userId, Long branchId, Long productId, Long ingredientId, Long variantId, JwtUser actor) { }
}
