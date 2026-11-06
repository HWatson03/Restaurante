package res.restaurante.restaurante.reportes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ReportesDto {
    private ReportesDto() { }
    public record Filtro(Long idSucursal, LocalDate desde, LocalDate hasta, Long idSesionCaja, Long idResponsable) { }
    public record VentaDia(LocalDate fechaOperativa, Long idSesionCaja, long cantidadVentas, BigDecimal ventasBrutas,
                           BigDecimal devoluciones, BigDecimal ventasNetas, BigDecimal pagosEfectivo,
                           BigDecimal pagosQr, BigDecimal reembolsosEfectivo) { }
    public record PagoMetodo(String metodo, BigDecimal monto) { }
    public record GastoVista(Instant fecha, Long idSesionCaja, Long idSucursal, String descripcion, String estado,
                             String metodoPago, BigDecimal monto) { }
    public record ConsumoVista(Instant fecha, Long idSesionCaja, Long idProducto, String producto, String tipo,
                               BigDecimal cantidad, String unidad, String referencia) { }
    public record ConsumoRecetaVista(LocalDate fechaOperativa,Long idSesionCaja,String plato,String insumo,
                                     BigDecimal cantidad,String referencia) { }
    public record Existencia(Long idProducto, String producto, BigDecimal saldoInicial, BigDecimal entradas,
                             BigDecimal salidas, BigDecimal saldoFinal) { }
    public record CajaVista(Long idSesionCaja,Long idResponsable,Instant apertura,Instant cierre,BigDecimal fondoInicial,
                            BigDecimal efectivoEsperado,BigDecimal efectivoContado,BigDecimal diferencia,
                            BigDecimal ventasEfectivo,BigDecimal devoluciones,BigDecimal gastos,BigDecimal retiros) { }
    public record Informe<T>(Instant generadoEn, Long idAutor, Filtro filtro, List<T> filas) { }
    public record ConsolidadoVentas(Instant generadoEn,Long idAutor,List<Long> sucursales,LocalDate desde,LocalDate hasta,
                                    long cantidadVentas,BigDecimal ventasBrutas,BigDecimal devoluciones,
                                    BigDecimal ventasNetas,BigDecimal pagosEfectivo,BigDecimal pagosQr,
                                    BigDecimal reembolsosEfectivo) { }
}
