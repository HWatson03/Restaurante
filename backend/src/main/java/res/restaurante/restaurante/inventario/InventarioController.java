package res.restaurante.restaurante.inventario;

import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import res.restaurante.restaurante.config.security.CurrentUser;

import static res.restaurante.restaurante.inventario.InventarioDto.*;
import static res.restaurante.restaurante.inventario.InventarioRequests.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/inventario")
public class InventarioController {
    private final InventarioService inventario;
    private final RecepcionInsumosService recepciones;

    @GetMapping("/sucursales/{idSucursal}/recepciones")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'inventario.consultar')")
    public List<RecepcionInsumosService.Recepcion> recepciones(
            @PathVariable Long idSucursal,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(required = false) String busqueda,
            @RequestParam(required = false) Boolean observada,
            @RequestParam MultiValueMap<String, String> parametros) {
        return recepciones.listar(CurrentUser.actual(), idSucursal, pagina, filtrosRecepciones(parametros, busqueda, observada));
    }

    @GetMapping("/sucursales/{idSucursal}/recepciones/filtros")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'inventario.consultar')")
    public RecepcionInsumosService.OpcionesFiltros filtrosRecepciones(
            @PathVariable Long idSucursal,
            @RequestParam(required = false) String busqueda,
            @RequestParam(required = false) Boolean observada,
            @RequestParam MultiValueMap<String, String> parametros) {
        return recepciones.opcionesFiltros(CurrentUser.actual(), idSucursal, filtrosRecepciones(parametros, busqueda, observada));
    }

    @PostMapping("/sucursales/{idSucursal}/recepciones")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'inventario.entradas')")
    public RecepcionInsumosService.Recepcion recibir(
            @PathVariable Long idSucursal,
            @RequestHeader("Idempotency-Key") String clave,
            @Valid @RequestBody RecepcionRequest request) {
        return recepciones.registrar(CurrentUser.actual(), idSucursal, request.aSolicitud(), clave);
    }

    @GetMapping("/sucursales/{idSucursal}/articulos/{idProducto}/saldo")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'inventario.consultar')")
    public Saldo saldo(@PathVariable Long idSucursal, @PathVariable Long idProducto) {
        return inventario.saldo(CurrentUser.actual(), idSucursal, idProducto);
    }

    @GetMapping("/sucursales/{idSucursal}/articulos/{idProducto}/movimientos")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'inventario.consultar')")
    public List<Movimiento> movimientos(
            @PathVariable Long idSucursal,
            @PathVariable Long idProducto,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "50") int tamano) {
        return inventario.movimientos(CurrentUser.actual(), idSucursal, idProducto, pagina, tamano);
    }

    @PostMapping("/sucursales/{idSucursal}/articulos/{idProducto}/stock-inicial")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'inventario.entradas')")
    public Movimiento stockInicial(
            @PathVariable Long idSucursal,
            @PathVariable Long idProducto,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody LoteRequest r) {
        return inventario.registrarEntrada(CurrentUser.actual(), idSucursal, idProducto, r.aSolicitud(key), true);
    }

    @PostMapping("/sucursales/{idSucursal}/articulos/{idProducto}/entradas")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'inventario.entradas')")
    public Movimiento entrada(
            @PathVariable Long idSucursal,
            @PathVariable Long idProducto,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody LoteRequest r) {
        return inventario.registrarEntrada(CurrentUser.actual(), idSucursal, idProducto, r.aSolicitud(key), false);
    }

    @PostMapping("/sucursales/{idSucursal}/articulos/{idProducto}/mermas")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'inventario.mermas')")
    public List<Movimiento> merma(
            @PathVariable Long idSucursal,
            @PathVariable Long idProducto,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody OperacionRequest r) {
        return inventario.registrarMerma(CurrentUser.actual(), idSucursal, idProducto, r.aSolicitud(key));
    }

    @PostMapping("/sucursales/{idSucursal}/articulos/{idProducto}/ajustes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'inventario.ajustes')")
    public List<Movimiento> ajustar(
            @PathVariable Long idSucursal,
            @PathVariable Long idProducto,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody AjusteRequest r) {
        return inventario.ajustar(CurrentUser.actual(), idSucursal, idProducto, r.aSolicitud(key));
    }

    @PostMapping("/sucursales/{idSucursal}/movimientos/{idMovimiento}/revertir")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'inventario.ajustes')")
    public Movimiento revertir(
            @PathVariable Long idSucursal,
            @PathVariable Long idMovimiento,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody ReversionRequest r) {
        return inventario.revertir(CurrentUser.actual(), idSucursal, idMovimiento, r.motivo(), key);
    }

    @PutMapping("/sucursales/{idSucursal}/articulos/{idProducto}/stock-minimo")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'inventario.ajustes')")
    public StockMinimo stockMinimo(
            @PathVariable Long idSucursal,
            @PathVariable Long idProducto,
            @Valid @RequestBody StockMinimoRequest r) {
        return inventario.configurarStockMinimo(CurrentUser.actual(), idSucursal, idProducto, r.cantidadMinima());
    }

    @GetMapping("/sucursales/{idSucursal}/alertas")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'inventario.consultar')")
    public List<Alerta> alertas(@PathVariable Long idSucursal) {
        return inventario.alertas(CurrentUser.actual(), idSucursal);
    }

    @PostMapping("/sucursales/{idSucursal}/articulos/{idProducto}/reservas")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'ventas.cobrar')")
    public Reserva reservar(
            @PathVariable Long idSucursal,
            @PathVariable Long idProducto,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody ReservaRequest r) {
        return inventario.reservar(CurrentUser.actual(), idSucursal, idProducto, r.aSolicitud(key));
    }

    @PostMapping("/sucursales/{idSucursal}/reservas/{idReserva}/liberar")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'ventas.cobrar')")
    public Reserva liberar(@PathVariable Long idSucursal, @PathVariable Long idReserva) {
        return inventario.liberarReserva(CurrentUser.actual(), idSucursal, idReserva);
    }

    @PostMapping("/sucursales/{idSucursal}/reservas/{idReserva}/consumir")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'ventas.cobrar')")
    public List<Movimiento> consumirReserva(
            @PathVariable Long idSucursal,
            @PathVariable Long idReserva,
            @RequestHeader("Idempotency-Key") String key) {
        return inventario.consumirReserva(CurrentUser.actual(), idSucursal, idReserva, key);
    }

    @PostMapping("/sucursales/{idSucursal}/preparaciones")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'ventas.cobrar')")
    public List<Movimiento> preparar(
            @PathVariable Long idSucursal,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody PreparacionRequest r) {
        return inventario.consumirReceta(
                CurrentUser.actual(), idSucursal, r.idProducto(), r.idRecetaVersion(), r.porciones(), r.referencia(), key);
    }

    @PostMapping("/sucursales/{idSucursal}/conteos")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'inventario.conteos')")
    public Conteo iniciarConteo(
            @PathVariable Long idSucursal,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody ConteoRequest r) {
        return inventario.iniciarConteo(CurrentUser.actual(), idSucursal, r.aSolicitud(key));
    }

    @PutMapping("/sucursales/{idSucursal}/conteos/{idConteo}/articulos/{idProducto}")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'inventario.conteos')")
    public Conteo contar(
            @PathVariable Long idSucursal,
            @PathVariable Long idConteo,
            @PathVariable Long idProducto,
            @Valid @RequestBody ConteoCantidadRequest r) {
        return inventario.ingresarConteo(CurrentUser.actual(), idSucursal, idConteo, idProducto, r.cantidadContada());
    }

    @PostMapping("/sucursales/{idSucursal}/conteos/{idConteo}/confirmar")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'inventario.conteos')")
    public Conteo confirmar(@PathVariable Long idSucursal, @PathVariable Long idConteo) {
        return inventario.confirmarConteo(CurrentUser.actual(), idSucursal, idConteo);
    }

    @PostMapping("/sucursales/{idSucursal}/conteos/{idConteo}/cancelar")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'inventario.conteos')")
    public Conteo cancelar(@PathVariable Long idSucursal, @PathVariable Long idConteo) {
        return inventario.cancelarConteo(CurrentUser.actual(), idSucursal, idConteo);
    }

    private static RecepcionInsumosService.Filtros filtrosRecepciones(
            MultiValueMap<String, String> parametros, String busqueda, Boolean observada) {
        return new RecepcionInsumosService.Filtros(
                busqueda,
                parametros.getOrDefault("articulo", List.of()),
                parametros.getOrDefault("responsable", List.of()),
                observada);
    }
}
