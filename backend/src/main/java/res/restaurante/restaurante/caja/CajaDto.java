package res.restaurante.restaurante.caja;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public final class CajaDto {
    private CajaDto() { }

    /* ---------- Solicitudes ---------- */

    public record Abrir(
            @NotNull @DecimalMin("0.00") BigDecimal fondoInicial,
            @Positive Long idResponsable,
            @Positive Long idSesionOrigen) {
    }

    public record Cerrar(
            @NotNull @DecimalMin("0.00") BigDecimal efectivoContado,
            @Size(max = 240) String motivo) {
    }

    public record CategoriaBody(@NotBlank @Size(max = 100) String nombre) {
    }

    public record GastoRequest(
            @NotNull @Positive Long idCategoria,
            @NotBlank @Size(max = 240) String descripcion,
            @NotNull @DecimalMin("0.01") BigDecimal monto,
            @NotBlank String metodoPago,
            @Positive Long idProveedor,
            @Positive Long idRecepcionInventario,
            @Positive Long idProducto,
            @DecimalMin("0.000001") BigDecimal cantidadInventario,
            LocalDate fechaComprobante) {
    }

    public record Motivo(@NotBlank @Size(max = 240) String motivo) {
    }

    public record Entrega(
            @NotNull @DecimalMin("0.01") BigDecimal monto,
            @NotBlank @Size(max = 160) String referencia) {
    }

    public record AperturaRequest(BigDecimal fondoInicial, Long idResponsable, Long idSesionOrigen) { }
    public record CierreRequest(BigDecimal efectivoContado) { }
    public record MovimientoRequest(BigDecimal monto, String referencia) { }
    public record CategoriaRequest(String nombre) { }
    public record EntregaCustodiaRequest(BigDecimal monto, String referencia) { }

    /* ---------- Respuestas ---------- */

    public record Caja(
            Long idSesion,
            String estado,
            Long idResponsable,
            Long idActorApertura,
            Long idActorCierre,
            BigDecimal fondoInicial,
            Long idSesionOrigen,
            BigDecimal diferenciaFondoAnterior,
            BigDecimal efectivoEsperado,
            BigDecimal efectivoContado,
            BigDecimal diferencia,
            Instant fechaApertura,
            Instant fechaCierre,
            String motivoCierre) {
    }

    public record Movimiento(Long idMovimiento, String tipo, BigDecimal monto, String referencia, Instant fecha) { }
    public record Categoria(Long idCategoria, String nombre, boolean activa) { }
    public record Gasto(
            Long idGasto,
            String descripcion,
            BigDecimal monto,
            String metodoPago,
            String estado,
            Long idCategoria,
            Long idProveedor,
            LocalDate fechaComprobante,
            Instant fecha,
            List<Long> comprobantes) {
    }

    public record Custodia(Long idCustodia, Long idSesionOrigen, BigDecimal montoPendiente, String estado) { }
    public record Comprobante(Long idComprobante, String tipoContenido, long tamanoBytes, UUID claveAlmacenamiento) { }

    /** Situación de la sucursal para la cajera: caja abierta (si existe) y efectivo pendiente de una caja anterior. */
    public record Turno(Caja sesionAbierta, Custodia custodiaPendiente) { }

    /** Desglose del efectivo esperado de una sesión, para contar sin adivinar. Las líneas suman el esperado (salvo custodia al cierre). */
    public record Resumen(
            Long idSesion,
            String estado,
            BigDecimal fondoInicial,
            BigDecimal ventasEfectivo,
            BigDecimal devolucionesEfectivo,
            BigDecimal depositos,
            BigDecimal retiros,
            BigDecimal gastosEfectivo,
            BigDecimal retirosCustodia,
            BigDecimal efectivoEsperado,
            long cantidadVentas,
            List<PagoMetodo> ventasPorMetodo) {
    }

    public record PagoMetodo(String metodo, BigDecimal monto) { }
}
