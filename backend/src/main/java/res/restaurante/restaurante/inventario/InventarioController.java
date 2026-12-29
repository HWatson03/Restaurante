package res.restaurante.restaurante.inventario;

import java.math.BigDecimal;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import res.restaurante.restaurante.config.security.CurrentUser;
import res.restaurante.restaurante.config.security.JwtUser;

import static res.restaurante.restaurante.inventario.InventarioDto.*;

@RestController
@RequestMapping("/api/v1/inventario")
public class InventarioController {
    private final InventarioService inventario;
    private final RecepcionInsumosService recepciones;

    public InventarioController(InventarioService inventario, RecepcionInsumosService recepciones) {
        this.inventario = inventario;
        this.recepciones = recepciones;
    }

    @GetMapping("/sucursales/{idSucursal}/recepciones")
    public List<RecepcionInsumosService.Recepcion> recepciones(Authentication auth, @PathVariable Long idSucursal,
            @RequestParam(defaultValue = "0") int pagina, @RequestParam(required = false) String busqueda,
            @RequestParam(required = false) Boolean observada, @RequestParam MultiValueMap<String, String> parametros) {
        return recepciones.listar(principal(auth), idSucursal, pagina, filtrosRecepciones(parametros, busqueda, observada));
    }

    @GetMapping("/sucursales/{idSucursal}/recepciones/filtros")
    public RecepcionInsumosService.OpcionesFiltros filtrosRecepciones(Authentication auth, @PathVariable Long idSucursal,
            @RequestParam(required = false) String busqueda, @RequestParam(required = false) Boolean observada,
            @RequestParam MultiValueMap<String, String> parametros) {
        return recepciones.opcionesFiltros(principal(auth), idSucursal, filtrosRecepciones(parametros, busqueda, observada));
    }

    private static RecepcionInsumosService.Filtros filtrosRecepciones(MultiValueMap<String, String> parametros,
            String busqueda, Boolean observada) {
        return new RecepcionInsumosService.Filtros(busqueda, parametros.getOrDefault("articulo", List.of()),
                parametros.getOrDefault("responsable", List.of()), observada);
    }

    @PostMapping("/sucursales/{idSucursal}/recepciones")
    @ResponseStatus(HttpStatus.CREATED)
    public RecepcionInsumosService.Recepcion recibir(Authentication auth, @PathVariable Long idSucursal,
            @RequestHeader("Idempotency-Key") String clave, @Valid @RequestBody RecepcionRequest request) {
        return recepciones.registrar(principal(auth), idSucursal,
                new RecepcionInsumosService.Solicitud(request.idDetalleOrigen(), request.cantidadOrigen(),
                        request.lineas().stream().map(l -> new RecepcionInsumosService.Linea(
                                l.idProducto(), l.tamano(), l.recibida(), l.observada(), l.motivo())).toList()), clave);
    }

    public record RecepcionRequest(@Positive Long idDetalleOrigen,
            @Digits(integer = 12, fraction = 6) @DecimalMin("0.000001") BigDecimal cantidadOrigen,
            @NotNull @Size(min = 1, max = 100) List<@NotNull @Valid LineaRecepcionRequest> lineas) { }
    public record LineaRecepcionRequest(@NotNull @Positive Long idProducto, @Size(max = 60) String tamano,
            @NotNull @Digits(integer = 12, fraction = 6) @DecimalMin("0.000001") BigDecimal recibida,
            @Digits(integer = 12, fraction = 6) @DecimalMin("0") BigDecimal observada,
            @Size(max = 240) String motivo) { }

    @GetMapping("/sucursales/{idSucursal}/articulos/{idProducto}/saldo")
    public Saldo saldo(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idProducto){return inventario.saldo(principal(auth),idSucursal,idProducto);}
    @GetMapping("/sucursales/{idSucursal}/articulos/{idProducto}/movimientos")
    public List<Movimiento> movimientos(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idProducto,
            @RequestParam(defaultValue="0") int pagina,@RequestParam(defaultValue="50") int tamano){return inventario.movimientos(principal(auth),idSucursal,idProducto,pagina,tamano);}

    @PostMapping("/sucursales/{idSucursal}/articulos/{idProducto}/stock-inicial")
    @ResponseStatus(HttpStatus.CREATED)
    public Movimiento stockInicial(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idProducto,@RequestHeader("Idempotency-Key") String key,@Valid @RequestBody LoteRequest r){
        return inventario.registrarEntrada(principal(auth),idSucursal,idProducto,new LoteSolicitud(r.cantidad(),r.fechaVencimiento(),r.codigoLoteExterno(),r.referencia(),key),true);
    }
    @PostMapping("/sucursales/{idSucursal}/articulos/{idProducto}/entradas")
    @ResponseStatus(HttpStatus.CREATED)
    public Movimiento entrada(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idProducto,@RequestHeader("Idempotency-Key") String key,@Valid @RequestBody LoteRequest r){
        return inventario.registrarEntrada(principal(auth),idSucursal,idProducto,new LoteSolicitud(r.cantidad(),r.fechaVencimiento(),r.codigoLoteExterno(),r.referencia(),key),false);
    }
    @PostMapping("/sucursales/{idSucursal}/articulos/{idProducto}/mermas")
    @ResponseStatus(HttpStatus.CREATED)
    public List<Movimiento> merma(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idProducto,@RequestHeader("Idempotency-Key") String key,@Valid @RequestBody OperacionRequest r){
        return inventario.registrarMerma(principal(auth),idSucursal,idProducto,new OperacionSolicitud(r.cantidad(),r.referencia(),r.motivo(),key));
    }
    @PostMapping("/sucursales/{idSucursal}/articulos/{idProducto}/ajustes")
    @ResponseStatus(HttpStatus.CREATED)
    public List<Movimiento> ajustar(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idProducto,@RequestHeader("Idempotency-Key") String key,@Valid @RequestBody AjusteRequest r){
        return inventario.ajustar(principal(auth),idSucursal,idProducto,new AjusteSolicitud(r.incrementar(),r.cantidad(),r.referencia(),r.motivo(),key));
    }
    @PostMapping("/sucursales/{idSucursal}/movimientos/{idMovimiento}/revertir")
    @ResponseStatus(HttpStatus.CREATED)
    public Movimiento revertir(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idMovimiento,
            @RequestHeader("Idempotency-Key") String key,@Valid @RequestBody ReversionRequest r){
        return inventario.revertir(principal(auth),idSucursal,idMovimiento,r.motivo(),key);
    }
    @PutMapping("/sucursales/{idSucursal}/articulos/{idProducto}/stock-minimo")
    public StockMinimo stockMinimo(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idProducto,@Valid @RequestBody StockMinimoRequest r){
        return inventario.configurarStockMinimo(principal(auth),idSucursal,idProducto,r.cantidadMinima());
    }
    @GetMapping("/sucursales/{idSucursal}/alertas")
    public List<Alerta> alertas(Authentication auth,@PathVariable Long idSucursal){return inventario.alertas(principal(auth),idSucursal);}
    @PostMapping("/sucursales/{idSucursal}/articulos/{idProducto}/reservas")
    @ResponseStatus(HttpStatus.CREATED)
    public Reserva reservar(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idProducto,@RequestHeader("Idempotency-Key") String key,@Valid @RequestBody ReservaRequest r){
        return inventario.reservar(principal(auth),idSucursal,idProducto,new ReservaSolicitud(r.cantidad(),r.referencia(),key));
    }
    @PostMapping("/sucursales/{idSucursal}/reservas/{idReserva}/liberar")
    public Reserva liberar(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idReserva){return inventario.liberarReserva(principal(auth),idSucursal,idReserva);}
    @PostMapping("/sucursales/{idSucursal}/reservas/{idReserva}/consumir")
    public List<Movimiento> consumirReserva(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idReserva,@RequestHeader("Idempotency-Key") String key){
        return inventario.consumirReserva(principal(auth),idSucursal,idReserva,key);
    }
    @PostMapping("/sucursales/{idSucursal}/preparaciones")
    @ResponseStatus(HttpStatus.CREATED)
    public List<Movimiento> preparar(Authentication auth,@PathVariable Long idSucursal,@RequestHeader("Idempotency-Key") String key,@Valid @RequestBody PreparacionRequest r){
        return inventario.consumirReceta(principal(auth),idSucursal,r.idProducto(),r.idRecetaVersion(),r.porciones(),r.referencia(),key);
    }

    @PostMapping("/sucursales/{idSucursal}/conteos")
    @ResponseStatus(HttpStatus.CREATED)
    public Conteo iniciarConteo(Authentication auth,@PathVariable Long idSucursal,@RequestHeader("Idempotency-Key") String key,@Valid @RequestBody ConteoRequest r){return inventario.iniciarConteo(principal(auth),idSucursal,new ConteoSolicitud(r.motivo(),r.idProductos(),key));}
    @PutMapping("/sucursales/{idSucursal}/conteos/{idConteo}/articulos/{idProducto}")
    public Conteo contar(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idConteo,@PathVariable Long idProducto,@Valid @RequestBody ConteoCantidadRequest r){return inventario.ingresarConteo(principal(auth),idSucursal,idConteo,idProducto,r.cantidadContada());}
    @PostMapping("/sucursales/{idSucursal}/conteos/{idConteo}/confirmar")
    public Conteo confirmar(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idConteo){return inventario.confirmarConteo(principal(auth),idSucursal,idConteo);}
    @PostMapping("/sucursales/{idSucursal}/conteos/{idConteo}/cancelar")
    public Conteo cancelar(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idConteo){return inventario.cancelarConteo(principal(auth),idSucursal,idConteo);}

    private JwtUser principal(Authentication auth){return CurrentUser.requerir(auth);}
    public record LoteRequest(@NotNull @DecimalMin(value="0.000001") BigDecimal cantidad,java.time.LocalDate fechaVencimiento,
            @Size(max=120) String codigoLoteExterno,@Size(max=160) String referencia){}
    public record OperacionRequest(@NotNull @DecimalMin(value="0.000001") BigDecimal cantidad,@NotBlank @Size(max=160) String referencia,
            @NotBlank @Size(max=240) String motivo){}
    public record ReversionRequest(@NotBlank @Size(max=240) String motivo){}
    public record AjusteRequest(boolean incrementar,@NotNull @DecimalMin(value="0.000001") BigDecimal cantidad,
            @NotBlank @Size(max=160) String referencia,@NotBlank @Size(max=240) String motivo){}
    public record StockMinimoRequest(@NotNull @DecimalMin(value="0.00") BigDecimal cantidadMinima){}
    public record ReservaRequest(@NotNull @DecimalMin(value="0.000001") BigDecimal cantidad,@NotBlank @Size(max=160) String referencia){}
    public record PreparacionRequest(@NotNull @Positive Long idProducto,@NotNull @Positive Long idRecetaVersion,
            @NotNull @DecimalMin(value="0.000001") BigDecimal porciones,@NotBlank @Size(max=160) String referencia){}
    public record ConteoRequest(@NotBlank @Size(max=240) String motivo,@NotNull @Size(min=1,max=1000) List<@NotNull @Positive Long> idProductos){}
    public record ConteoCantidadRequest(@NotNull @DecimalMin(value="0.00") BigDecimal cantidadContada){}
}
