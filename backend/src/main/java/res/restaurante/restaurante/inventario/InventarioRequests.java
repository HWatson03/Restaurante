package res.restaurante.restaurante.inventario;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import static res.restaurante.restaurante.inventario.InventarioDto.*;

/** Solicitudes HTTP validadas para el módulo de inventario, recepciones y conteos físicos. */
public final class InventarioRequests {
    private InventarioRequests() { }

    public record RecepcionRequest(
            @Positive Long idDetalleOrigen,
            @Digits(integer = 12, fraction = 6) @DecimalMin("0.000001") BigDecimal cantidadOrigen,
            @NotNull @Size(min = 1, max = 100) List<@NotNull @Valid LineaRecepcionRequest> lineas) {

        RecepcionInsumosService.Solicitud aSolicitud() {
            return new RecepcionInsumosService.Solicitud(
                    idDetalleOrigen,
                    cantidadOrigen,
                    lineas.stream().map(LineaRecepcionRequest::aLinea).toList());
        }
    }

    public record LineaRecepcionRequest(
            @NotNull @Positive Long idProducto,
            @Size(max = 60) String tamano,
            @NotNull @Digits(integer = 12, fraction = 6) @DecimalMin("0.000001") BigDecimal recibida,
            @Digits(integer = 12, fraction = 6) @DecimalMin("0") BigDecimal observada,
            @Size(max = 240) String motivo) {

        RecepcionInsumosService.Linea aLinea() {
            return new RecepcionInsumosService.Linea(idProducto, tamano, recibida, observada, motivo);
        }
    }

    public record LoteRequest(
            @NotNull @DecimalMin("0.000001") BigDecimal cantidad,
            LocalDate fechaVencimiento,
            @Size(max = 120) String codigoLoteExterno,
            @Size(max = 160) String referencia) {

        LoteSolicitud aSolicitud(String key) {
            return new LoteSolicitud(cantidad, fechaVencimiento, codigoLoteExterno, referencia, key);
        }
    }

    public record OperacionRequest(
            @NotNull @DecimalMin("0.000001") BigDecimal cantidad,
            @NotBlank @Size(max = 160) String referencia,
            @NotBlank @Size(max = 240) String motivo) {

        OperacionSolicitud aSolicitud(String key) {
            return new OperacionSolicitud(cantidad, referencia, motivo, key);
        }
    }

    public record ReversionRequest(@NotBlank @Size(max = 240) String motivo) { }

    public record AjusteRequest(
            boolean incrementar,
            @NotNull @DecimalMin("0.000001") BigDecimal cantidad,
            @NotBlank @Size(max = 160) String referencia,
            @NotBlank @Size(max = 240) String motivo) {

        AjusteSolicitud aSolicitud(String key) {
            return new AjusteSolicitud(incrementar, cantidad, referencia, motivo, key);
        }
    }

    public record StockMinimoRequest(@NotNull @DecimalMin("0.00") BigDecimal cantidadMinima) { }

    public record ReservaRequest(
            @NotNull @DecimalMin("0.000001") BigDecimal cantidad,
            @NotBlank @Size(max = 160) String referencia) {

        ReservaSolicitud aSolicitud(String key) {
            return new ReservaSolicitud(cantidad, referencia, key);
        }
    }

    public record PreparacionRequest(
            @NotNull @Positive Long idProducto,
            @NotNull @Positive Long idRecetaVersion,
            @NotNull @DecimalMin("0.000001") BigDecimal porciones,
            @NotBlank @Size(max = 160) String referencia) {
    }

    public record ConteoRequest(
            @NotBlank @Size(max = 240) String motivo,
            @NotNull @Size(min = 1, max = 1000) List<@NotNull @Positive Long> idProductos) {

        ConteoSolicitud aSolicitud(String key) {
            return new ConteoSolicitud(motivo, idProductos, key);
        }
    }

    public record ConteoCantidadRequest(@NotNull @DecimalMin("0.00") BigDecimal cantidadContada) { }
}
