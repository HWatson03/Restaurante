package res.restaurante.restaurante.caja;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
public final class CajaDto {
    private CajaDto(){}
    public record AperturaRequest(BigDecimal fondoInicial,Long idResponsable,Long idSesionOrigen){}
    public record CierreRequest(BigDecimal efectivoContado){}
    public record MovimientoRequest(BigDecimal monto,String referencia){}
    public record CategoriaRequest(String nombre){}
    public record GastoRequest(Long idCategoria,String descripcion,BigDecimal monto,String metodoPago,Long idProveedor,Long idRecepcionInventario,Long idProducto,BigDecimal cantidadInventario,java.time.LocalDate fechaComprobante){}
    public record Caja(Long idSesion,String estado,Long idResponsable,Long idActorApertura,Long idActorCierre,BigDecimal fondoInicial,Long idSesionOrigen,BigDecimal diferenciaFondoAnterior,BigDecimal efectivoEsperado,BigDecimal efectivoContado,BigDecimal diferencia,Instant fechaApertura,Instant fechaCierre,String motivoCierre){}
    public record Movimiento(Long idMovimiento,String tipo,BigDecimal monto,String referencia,Instant fecha){}
    public record Categoria(Long idCategoria,String nombre,boolean activa){}
    public record Gasto(Long idGasto,String descripcion,BigDecimal monto,String metodoPago,String estado,Long idCategoria,Long idProveedor,java.time.LocalDate fechaComprobante,Instant fecha,List<Long> comprobantes){}
    public record Custodia(Long idCustodia,Long idSesionOrigen,BigDecimal montoPendiente,String estado){}
    public record EntregaCustodiaRequest(BigDecimal monto,String referencia){}
    public record Comprobante(Long idComprobante,String tipoContenido,long tamanoBytes,java.util.UUID claveAlmacenamiento){}
    /** Situación de la sucursal para la cajera: caja abierta (si existe) y efectivo pendiente de una caja anterior. */
    public record Turno(Caja sesionAbierta,Custodia custodiaPendiente){}
    /** Desglose del efectivo esperado de una sesión, para contar sin adivinar. Las líneas suman el esperado (salvo custodia al cierre). */
    public record Resumen(Long idSesion,String estado,BigDecimal fondoInicial,BigDecimal ventasEfectivo,BigDecimal devolucionesEfectivo,BigDecimal depositos,BigDecimal retiros,BigDecimal gastosEfectivo,BigDecimal retirosCustodia,BigDecimal efectivoEsperado,long cantidadVentas,List<PagoMetodo> ventasPorMetodo){}
    public record PagoMetodo(String metodo,BigDecimal monto){}
}
