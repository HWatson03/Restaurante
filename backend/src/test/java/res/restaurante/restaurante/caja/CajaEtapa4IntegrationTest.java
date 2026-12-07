package res.restaurante.restaurante.caja;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Callable;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.caja.repositorio.CustodiaEfectivoRepository;
import res.restaurante.restaurante.caja.repositorio.GastoRepository;
import res.restaurante.restaurante.config.security.JwtUser;

@SpringBootTest
class CajaEtapa4IntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired CajaService caja;
    @Autowired CustodiaEfectivoRepository custodias;
    @Autowired GastoRepository gastos;

    @AfterEach
    void limpiarSeguridad() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @Transactional
    void unaCajaPorSucursalExigeMotivoYReconciliaCustodiaEnLaSiguienteApertura() {
        Fixture f = fixture();
        CajaDto.Caja abierta = caja.abrir(f.actor(), f.sucursal(), new BigDecimal("100.00"), null, null);

        ResponseStatusException segundaApertura = assertThrows(ResponseStatusException.class,
                () -> caja.abrir(f.actor(), f.sucursal(), BigDecimal.ZERO, null, null));
        assertEquals(409, segundaApertura.getStatusCode().value());

        ResponseStatusException cierreSinMotivo = assertThrows(ResponseStatusException.class,
                () -> caja.cerrar(f.actor(), f.sucursal(), abierta.idSesion(), new BigDecimal("95.00"), null));
        assertEquals(400, cierreSinMotivo.getStatusCode().value());

        CajaDto.Caja cerrada = caja.cerrar(f.actor(), f.sucursal(), abierta.idSesion(),
                new BigDecimal("95.00"), "Faltante contado al cierre");
        assertEquals(0, new BigDecimal("-5.00").compareTo(cerrada.diferencia()));
        var custodia = custodias.findAllByIdSesionCajaOrderByFechaCreacionDesc(abierta.idSesion()).getFirst();
        var retiroParcial = caja.entregarCustodia(f.actor(), f.sucursal(), abierta.idSesion(),
                custodia.getIdCustodiaEfectivo(), new BigDecimal("10.00"), "Retiro parcial", "ret-parcial-" + f.sufijo());
        assertEquals(0, new BigDecimal("85.00").compareTo(retiroParcial.montoPendiente()));

        CajaDto.Caja siguiente = caja.abrir(f.actor(), f.sucursal(), new BigDecimal("82.00"), null,
                abierta.idSesion());
        assertEquals(0, new BigDecimal("-3.00").compareTo(siguiente.diferenciaFondoAnterior()));
        ResponseStatusException retiroTraslado = assertThrows(ResponseStatusException.class,
                () -> caja.entregarCustodia(f.actor(), f.sucursal(), abierta.idSesion(),
                        custodia.getIdCustodiaEfectivo(), BigDecimal.ONE, "Retiro tardío", "ret-" + f.sufijo()));
        assertEquals(409, retiroTraslado.getStatusCode().value());
    }

    @Test
    @Transactional
    void corregirGastoCerradoRegistraCompensacionEnLaCajaActual() {
        Fixture f = fixture();
        CajaDto.Caja original = caja.abrir(f.actor(), f.sucursal(), new BigDecimal("100.00"), null, null);
        CajaDto.Categoria categoria = caja.crearCategoria(f.actor(), f.sucursal(), "Servicios " + f.sufijo());
        CajaDto.Gasto gasto = caja.gasto(f.actor(), f.sucursal(), original.idSesion(),
                new CajaDto.GastoRequest(categoria.idCategoria(), "Servicio duplicado", new BigDecimal("10.00"),
                        "EFECTIVO", null, null, null, null, null), "gasto-" + f.sufijo());
        caja.cerrar(f.actor(), f.sucursal(), original.idSesion(), new BigDecimal("90.00"), null);
        CajaDto.Caja actual = caja.abrir(f.actor(), f.sucursal(), new BigDecimal("88.00"), null, original.idSesion());

        CajaDto.Gasto corregido = caja.corregirGasto(f.actor(), f.sucursal(), gasto.idGasto(),
                "Se registró dos veces", "corregir-" + f.sufijo());

        assertEquals("REVERSADO", gastos.findByIdGastoAndIdSucursal(gasto.idGasto(), f.sucursal()).orElseThrow().getEstado());
        assertEquals("REVERSADO", corregido.estado());
        assertEquals(0, new BigDecimal("-2.00").compareTo(actual.diferenciaFondoAnterior()));
        assertEquals(0, new BigDecimal("98.00").compareTo(caja.obtener(f.actor(), f.sucursal(), actual.idSesion()).efectivoEsperado()));
        assertEquals(0, new BigDecimal("90.00").compareTo(caja.obtener(f.actor(), f.sucursal(), original.idSesion()).efectivoEsperado()));
    }

    @Test
    void aperturasConcurrentesDeUnaSucursalSoloPermitenUnaSesion() throws Exception {
        Fixture f = fixture();
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService workers = Executors.newFixedThreadPool(2)) {
            Future<Object> first = workers.submit(() -> abrirAlLiberar(start, f));
            Future<Object> second = workers.submit(() -> abrirAlLiberar(start, f));
            start.countDown();
            List<Object> results = List.of(first.get(), second.get());
            assertEquals(1, results.stream().filter(CajaDto.Caja.class::isInstance).count());
            assertEquals(1, results.stream().filter(ResponseStatusException.class::isInstance).count());
            ResponseStatusException conflict = (ResponseStatusException) results.stream()
                    .filter(ResponseStatusException.class::isInstance).findFirst().orElseThrow();
            assertEquals(409, conflict.getStatusCode().value());
        }
    }

    @Test
    @Transactional
    void gastoNoEfectivoNoReduceSaldoYReintentoIdempotenteNoDuplica() {
        Fixture f = fixture();
        CajaDto.Caja abierta = caja.abrir(f.actor(), f.sucursal(), new BigDecimal("100.00"), null, null);
        CajaDto.Categoria categoria = caja.crearCategoria(f.actor(), f.sucursal(), "Servicios " + f.sufijo());
        CajaDto.GastoRequest request = new CajaDto.GastoRequest(categoria.idCategoria(), "Pago QR proveedor",
                new BigDecimal("25.00"), "OTRO", null, null, null, null, null);

        CajaDto.Gasto primero = caja.gasto(f.actor(), f.sucursal(), abierta.idSesion(), request, "otro-" + f.sufijo());
        CajaDto.Gasto reintento = caja.gasto(f.actor(), f.sucursal(), abierta.idSesion(), request, "otro-" + f.sufijo());

        assertEquals(primero.idGasto(), reintento.idGasto());
        assertEquals(0, new BigDecimal("100.00").compareTo(
                caja.obtener(f.actor(), f.sucursal(), abierta.idSesion()).efectivoEsperado()));
    }

    @Test
    @Transactional
    void gastoEnEfectivoSinSaldoSuficienteSeRechazaSinGuardar() {
        Fixture f = fixture();
        CajaDto.Caja abierta = caja.abrir(f.actor(), f.sucursal(), BigDecimal.ZERO, null, null);
        CajaDto.Categoria categoria = caja.crearCategoria(f.actor(), f.sucursal(), "Servicios " + f.sufijo());
        String key = "sin-saldo-" + f.sufijo();
        CajaDto.GastoRequest request = new CajaDto.GastoRequest(categoria.idCategoria(), "Gasto mayor al saldo",
                new BigDecimal("1.00"), "EFECTIVO", null, null, null, null, null);

        ResponseStatusException conflict = assertThrows(ResponseStatusException.class,
                () -> caja.gasto(f.actor(), f.sucursal(), abierta.idSesion(), request, key));

        assertEquals(409, conflict.getStatusCode().value());
        assertEquals(true, gastos.findByIdSesionCajaAndClaveIdempotencia(abierta.idSesion(), key).isEmpty());
    }

    @Test
    void postgresRechazaMovimientoInsertadoDespuesDelCierre() {
        Fixture f = fixture();
        CajaDto.Caja abierta = caja.abrir(f.actor(), f.sucursal(), new BigDecimal("10.00"), null, null);
        caja.cerrar(f.actor(), f.sucursal(), abierta.idSesion(), new BigDecimal("10.00"), null);

        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "INSERT INTO movimientos_caja(id_sesion_caja,tipo,monto,referencia,idempotency_key) VALUES (?, 'DEPOSITO', 1.00, 'post cierre', ?)",
                abierta.idSesion(), "post-cierre-" + f.sufijo()));
    }

    @Test
    void depositoConcurrenteConCierreSeIncluyeAntesDelCierreOSeRechaza() throws Exception {
        Fixture f = fixture();
        CajaDto.Caja abierta = caja.abrir(f.actor(), f.sucursal(), new BigDecimal("50.00"), null, null);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService workers = Executors.newFixedThreadPool(2)) {
            Future<Object> close = workers.submit(() -> ejecutarConContexto(start, f.actor(),
                    () -> caja.cerrar(f.actor(), f.sucursal(), abierta.idSesion(), new BigDecimal("60.00"), "Cierre concurrente")));
            Future<Object> deposit = workers.submit(() -> ejecutarConContexto(start, f.actor(),
                    () -> caja.efectivo(f.actor(), f.sucursal(), abierta.idSesion(), "DEPOSITO",
                            new CajaDto.MovimientoRequest(new BigDecimal("10.00"), "Depósito concurrente"), "dep-conc-" + f.sufijo())));
            start.countDown();
            Object closeResult = close.get();
            Object depositResult = deposit.get();

            assertEquals(true, closeResult instanceof CajaDto.Caja);
            assertEquals(true, depositResult instanceof CajaDto.Movimiento || depositResult instanceof ResponseStatusException);
            BigDecimal expected = depositResult instanceof CajaDto.Movimiento
                    ? new BigDecimal("60.00") : new BigDecimal("50.00");
            assertEquals(0, expected.compareTo(
                    caja.obtener(f.actor(), f.sucursal(), abierta.idSesion()).efectivoEsperado()));
            if (depositResult instanceof ResponseStatusException conflict)
                assertEquals(409, conflict.getStatusCode().value());
        }
    }

    private Object ejecutarConContexto(CountDownLatch start, JwtUser actor, Callable<?> action) throws Exception {
        start.await();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(actor, null, List.of()));
        try {
            return action.call();
        } catch (ResponseStatusException e) {
            return e;
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private Object abrirAlLiberar(CountDownLatch start, Fixture f) {
        try {
            start.await();
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(f.actor(), null, List.of()));
            return caja.abrir(f.actor(), f.sucursal(), new BigDecimal("50.00"), null, null);
        } catch (ResponseStatusException e) {
            return e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private Fixture fixture() {
        String suffix = UUID.randomUUID().toString();
        Long personaId = jdbc.queryForObject("INSERT INTO personas(nombres) VALUES (?) RETURNING id_persona",
                Long.class, "Prueba caja");
        Long userId = jdbc.queryForObject("INSERT INTO usuarios(nombre_usuario,id_persona,password_hash) VALUES (?,?,?) RETURNING id_usuario",
                Long.class, "caja-test-" + suffix, personaId, "invalid-hash");
        Long branchId = jdbc.queryForObject("INSERT INTO sucursales(nombre) VALUES (?) RETURNING id_sucursal",
                Long.class, "Sucursal caja " + suffix);
        Long roleId = jdbc.queryForObject("SELECT id_rol FROM roles WHERE nombre='Administrador'", Long.class);
        jdbc.update("INSERT INTO asignaciones_usuario_sucursal(id_usuario,id_sucursal,id_rol,es_sucursal_operativa) VALUES (?,?,?,true)",
                userId, branchId, roleId);
        JwtUser actor = new JwtUser(userId, "caja-test", "session", "session-id", branchId, 0);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(actor, null, List.of()));
        return new Fixture(userId, branchId, actor, suffix);
    }

    private record Fixture(Long usuario, Long sucursal, JwtUser actor, String sufijo) { }
}
