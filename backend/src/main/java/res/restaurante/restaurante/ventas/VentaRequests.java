package res.restaurante.restaurante.ventas;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import static res.restaurante.restaurante.ventas.VentaDto.*;

/** Solicitudes HTTP validadas para el módulo de ventas, cobros, devoluciones y consumos internos. */
public final class VentaRequests {
    private VentaRequests() { }

    public record LineaBody(
            @NotNull @Positive Long idProducto,
            @NotNull @Positive Long idVarianteProducto,
            @NotNull @DecimalMin("0.000001") BigDecimal cantidad) {

        LineaSolicitud aSolicitud() {
            return new LineaSolicitud(idProducto, idVarianteProducto, cantidad);
        }
    }

    public record PedidoBody(
            @NotBlank String canal,
            @NotEmpty @Size(max = 100) List<@Valid LineaBody> lineas) {

        PedidoSolicitud aSolicitud() {
            return new PedidoSolicitud(canal, lineas.stream().map(LineaBody::aSolicitud).toList());
        }
    }

    public record EdicionBody(@NotEmpty @Size(max = 100) List<@Valid LineaBody> lineas) {
        PedidoSolicitud aSolicitud() {
            List<LineaSolicitud> mapeadas = lineas == null
                    ? null
                    : lineas.stream().map(l -> l == null ? null : l.aSolicitud()).toList();
            return new PedidoSolicitud(null, mapeadas);
        }
    }

    public record PagoBody(
            @NotBlank String metodo,
            @NotNull @DecimalMin("0.01") BigDecimal monto,
            Boolean qrConfirmado,
            @Size(max = 160) String referencia) {

        PagoSolicitud aSolicitud() {
            return new PagoSolicitud(metodo, monto, qrConfirmado, referencia);
        }
    }

    public record CobroBody(
            @NotEmpty @Size(max = 2) List<@Valid PagoBody> pagos,
            BigDecimal efectivoRecibido,
            @Size(max = 60) String nombreReferencia,
            boolean paraLlevar,
            Long idDespacho,
            boolean tamanoConfirmado) {

        CobroSolicitud aSolicitud() {
            return new CobroSolicitud(
                    pagos.stream().map(PagoBody::aSolicitud).toList(),
                    efectivoRecibido,
                    nombreReferencia,
                    paraLlevar,
                    idDespacho,
                    tamanoConfirmado);
        }
    }

    public record ConsumoBody(
            @NotBlank String tipo,
            @Size(max = 120) String beneficiario,
            @NotNull @Positive Long idProducto,
            @Positive Long idVarianteProducto,
            @NotNull @DecimalMin("0.000001") BigDecimal cantidad,
            @NotBlank @Size(max = 240) String motivo) {

        ConsumoSolicitud aSolicitud() {
            return new ConsumoSolicitud(tipo, beneficiario, idProducto, idVarianteProducto, cantidad, motivo);
        }
    }

    public record LineaDevolucionBody(
            @NotNull @Positive Long idProducto,
            @NotNull @Positive Long idVarianteProducto,
            @NotNull @DecimalMin("0.000001") BigDecimal cantidad,
            @NotBlank String condicion) {

        LineaDevolucionSolicitud aSolicitud() {
            return new LineaDevolucionSolicitud(idProducto, idVarianteProducto, cantidad, condicion);
        }
    }

    public record DevolucionBody(
            @NotEmpty @Size(max = 100) List<@Valid LineaDevolucionBody> lineas,
            @NotBlank @Size(max = 240) String motivo) {

        DevolucionSolicitud aSolicitud() {
            return new DevolucionSolicitud(
                    lineas.stream().map(LineaDevolucionBody::aSolicitud).toList(),
                    motivo);
        }
    }
}
