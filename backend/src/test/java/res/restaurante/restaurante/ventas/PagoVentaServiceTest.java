package res.restaurante.restaurante.ventas;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import res.restaurante.restaurante.acceso.AccesoService;
import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.caja.repositorio.SesionCajaRepository;
import res.restaurante.restaurante.ventas.repositorio.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class PagoVentaServiceTest {
    private final SesionCajaRepository sesiones = mock(SesionCajaRepository.class);
    private final OperacionVentaService operaciones = new OperacionVentaService(
            mock(AccesoService.class), mock(SucursalRepository.class), sesiones);
    private final PagoVentaService pagos = new PagoVentaService(sesiones, mock(PedidoBorradorRepository.class),
            mock(PedidoLineaRepository.class), mock(CorreccionPagoRepository.class), mock(PagoVentaRepository.class),
            operaciones);

    @Test
    void elQrNoAumentaElEfectivoExigido() {
        var efectivo = pagos.efectivo(List.of(
                new VentaDto.Pago("QR", new BigDecimal("15.50"), true, null),
                new VentaDto.Pago("EFECTIVO", new BigDecimal("4.50"), false, null)));
        assertEquals(new BigDecimal("4.50"), efectivo);
        assertEquals(efectivo, pagos.validarRecibido(null, efectivo));
        var error = assertThrows(ResponseStatusException.class,
                () -> pagos.validarRecibido(new BigDecimal("4.49"), efectivo));
        assertEquals(400, error.getStatusCode().value());
    }

    @Test
    void rechazaQrSinConfirmarYMetodosDuplicados() {
        var qr = new VentaDto.PagoSolicitud("QR", BigDecimal.ONE, false, null);
        var cash = new VentaDto.PagoSolicitud("EFECTIVO", BigDecimal.ONE, false, null);
        assertThrows(ResponseStatusException.class, () -> pagos.normalizarPagos(List.of(qr)));
        assertThrows(ResponseStatusException.class, () -> pagos.normalizarPagos(List.of(cash, cash)));
    }
}
