package res.restaurante.restaurante.ventas;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class VentaDto {
    private VentaDto() { }
    public record LineaSolicitud(Long idProducto,Long idVarianteProducto,BigDecimal cantidad) { }
    public record PedidoSolicitud(String canal,List<LineaSolicitud> lineas) { }
    public record PagoSolicitud(String metodo,BigDecimal monto,Boolean qrConfirmado,String referencia) { }
    public record CobroSolicitud(List<PagoSolicitud> pagos,BigDecimal efectivoRecibido,String nombreReferencia,
            boolean paraLlevar,Long idDespacho,boolean tamanoConfirmado) {
        public CobroSolicitud(List<PagoSolicitud> pagos,BigDecimal recibido){this(pagos,recibido,null,false,null,false);}
        public CobroSolicitud(List<PagoSolicitud> pagos){this(pagos,null);}
    }
    public record CorreccionSolicitud(String metodo,BigDecimal efectivoRecibido,Boolean qrConfirmado,
                                      String motivo,Long revisionPago) { }
    public record VentaTurno(Long idVenta,int numeroOrden,Instant fechaCobro,BigDecimal importeTotal) { }
    public record Linea(Long idProducto,Long idVarianteProducto,String producto,String variante,BigDecimal cantidad,
                        BigDecimal precioUnitario,BigDecimal importeTotal,Long idRecetaVersion) { }
    public record Reserva(Long idProducto,BigDecimal cantidad,Instant expira) { }
    public record Pedido(Long idPedido,String estado,String canal,BigDecimal importeTotal,Instant fechaExpiracionReserva,
                         List<Linea> lineas,List<Reserva> reservas) { }
    public record Pago(String metodo,BigDecimal monto,boolean qrConfirmado,String referencia) { }
    public record Venta(Long idVenta,Long idPedido,LocalDate fechaOperativa,int numeroOrden,BigDecimal importeTotal,
                        Instant fechaCobro,List<Linea> lineas,List<Pago> pagos,BigDecimal efectivoRecibido,BigDecimal cambio,
                        Long revisionPago,boolean cajaAbierta,String nombreReferencia,boolean paraLlevar,String canal) { }
    public record ConsumoSolicitud(String tipo,String beneficiario,Long idProducto,Long idVarianteProducto,
                                   BigDecimal cantidad,String motivo) { }
    public record ConsumoInterno(Long idConsumoInterno,String tipo,String beneficiario,String motivo,Long idProducto,
                                 Long idVarianteProducto,Long idRecetaVersion,BigDecimal cantidad,
                                 Instant fechaConsumo,List<Long> movimientosInventario) { }
    public record LineaDevolucionSolicitud(Long idProducto,Long idVarianteProducto,BigDecimal cantidad,String condicion) { }
    public record DevolucionSolicitud(List<LineaDevolucionSolicitud> lineas,String motivo) { }
    public record DevolucionLinea(Long idProducto,String producto,String variante,BigDecimal cantidad,BigDecimal importe,
                                  String condicion,boolean repuestoStock) { }
    public record Devolucion(Long idDevolucion,Long idVenta,BigDecimal importeTotal,String motivo,Instant fecha,
                             List<DevolucionLinea> lineas) { }
}
