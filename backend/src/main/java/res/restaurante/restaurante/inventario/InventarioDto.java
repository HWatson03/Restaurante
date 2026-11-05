package res.restaurante.restaurante.inventario;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class InventarioDto {
    private InventarioDto() { }
    public record LoteSolicitud(BigDecimal cantidad, LocalDate fechaVencimiento, String codigoLoteExterno,
                                String referencia, String claveIdempotencia) { }
    public record Saldo(Long idSucursal,Long idProducto,BigDecimal saldoFisico,BigDecimal reservado,
                        BigDecimal disponible,BigDecimal vencido) { }
    public record Alerta(String tipo,Long idProducto,String nombreProducto,BigDecimal cantidad,
                         LocalDate fechaVencimiento,String mensaje) { }
    public record StockMinimo(BigDecimal cantidadMinima) { }
    public record Movimiento(Long idMovimientoInventario,Long idProducto,Long idLoteInventario,String tipo,
                             BigDecimal cantidad,String referencia,String motivo,Instant fechaMovimiento) { }
    public record OperacionSolicitud(BigDecimal cantidad,String referencia,String motivo,String claveIdempotencia) { }
    public record AjusteSolicitud(boolean incrementar,BigDecimal cantidad,String referencia,String motivo,String claveIdempotencia) { }
    public record ReservaSolicitud(BigDecimal cantidad,String referencia,String claveIdempotencia) { }
    public record Reserva(Long idReservaInventario,Long idProducto,BigDecimal cantidad,String estado,
                          String referencia,Instant fechaExpiracion) { }
    public record ConteoSolicitud(String motivo,List<Long> idProductos,String claveIdempotencia) { }
    public record DetalleConteo(Long idProducto,BigDecimal cantidadSistema,BigDecimal cantidadContada,
                                BigDecimal diferencia) { }
    public record Conteo(Long idConteoInventario,String estado,String motivo,Instant fechaInicio,
                         Instant fechaCierre,List<DetalleConteo> detalles) { }
}
