package res.restaurante.restaurante.ventas;

import java.nio.charset.StandardCharsets;
import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import res.restaurante.restaurante.config.security.CurrentUser;

import static res.restaurante.restaurante.ventas.VentaDto.*;
import static res.restaurante.restaurante.ventas.VentaRequests.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/ventas/sucursales/{idSucursal}")
public class VentaController {
    private final VentaService ventas;
    private final ComprobanteVentaService comprobantes;

    @PostMapping("/pedidos")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'ventas.cobrar')")
    public Pedido crear(
            @PathVariable Long idSucursal,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody PedidoBody body) {
        return ventas.crear(CurrentUser.actual(), idSucursal, body.aSolicitud(), key);
    }

    @PutMapping("/pedidos/{idPedido}")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'ventas.cobrar')")
    public Pedido editar(
            @PathVariable Long idSucursal,
            @PathVariable Long idPedido,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody EdicionBody body) {
        return ventas.editar(CurrentUser.actual(), idSucursal, idPedido, body.aSolicitud(), key);
    }

    @GetMapping("/pedidos/{idPedido}")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'ventas.consultar')")
    public Pedido pedido(@PathVariable Long idSucursal, @PathVariable Long idPedido) {
        return ventas.pedido(CurrentUser.actual(), idSucursal, idPedido);
    }

    @PostMapping("/pedidos/{idPedido}/cobrar")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'ventas.cobrar')")
    public Venta cobrar(
            @PathVariable Long idSucursal,
            @PathVariable Long idPedido,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody CobroBody body) {
        return ventas.cobrar(CurrentUser.actual(), idSucursal, idPedido, body.aSolicitud(), key);
    }

    @GetMapping("/ventas/turno")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'ventas.consultar')")
    public List<VentaTurno> turno(@PathVariable Long idSucursal) {
        return ventas.turno(CurrentUser.actual(), idSucursal);
    }

    @PostMapping("/ventas/{idVenta}/correcciones-pago")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'ventas.corregir_pago')")
    public Venta corregir(
            @PathVariable Long idSucursal,
            @PathVariable Long idVenta,
            @RequestHeader("Idempotency-Key") String key,
            @RequestBody CorreccionSolicitud body) {
        return ventas.corregirPago(CurrentUser.actual(), idSucursal, idVenta, body, key);
    }

    @GetMapping("/ventas/{idVenta}")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'ventas.consultar')")
    public Venta venta(@PathVariable Long idSucursal, @PathVariable Long idVenta) {
        return ventas.venta(CurrentUser.actual(), idSucursal, idVenta);
    }

    @PostMapping("/ventas/{idVenta}/devoluciones")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'ventas.devolver')")
    public Devolucion devolver(
            @PathVariable Long idSucursal,
            @PathVariable Long idVenta,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody DevolucionBody body) {
        return ventas.devolver(CurrentUser.actual(), idSucursal, idVenta, body.aSolicitud(), key);
    }

    @GetMapping("/devoluciones/{idDevolucion}")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'ventas.consultar')")
    public Devolucion devolucion(@PathVariable Long idSucursal, @PathVariable Long idDevolucion) {
        return ventas.devolucion(CurrentUser.actual(), idSucursal, idDevolucion);
    }

    @PostMapping("/consumos-internos/pedido")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'ventas.cobrar')")
    public List<ConsumoInterno> consumoPedido(
            @PathVariable Long idSucursal,
            @RequestHeader("Idempotency-Key") String key,
            @RequestBody List<ConsumoSolicitud> lineas) {
        return ventas.consumoPedido(CurrentUser.actual(), idSucursal, lineas, key);
    }

    @PostMapping("/consumos-internos")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'ventas.cobrar')")
    public ConsumoInterno consumo(
            @PathVariable Long idSucursal,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody ConsumoBody body) {
        return ventas.consumoInterno(CurrentUser.actual(), idSucursal, body.aSolicitud(), key);
    }

    @GetMapping("/consumos-internos/{idConsumo}")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'ventas.consultar')")
    public ConsumoInterno consumo(@PathVariable Long idSucursal, @PathVariable Long idConsumo) {
        return ventas.consultarConsumo(CurrentUser.actual(), idSucursal, idConsumo);
    }

    @GetMapping(value = "/ventas/{idVenta}/comprobante", produces = "text/plain;charset=UTF-8")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'ventas.consultar')")
    public ResponseEntity<byte[]> comprobante(@PathVariable Long idSucursal, @PathVariable Long idVenta) {
        Venta sale = ventas.venta(CurrentUser.actual(), idSucursal, idVenta);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "plain", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("venta-" + sale.numeroOrden() + ".txt").build().toString())
                .body(comprobantes.generarTexto(sale));
    }
}
