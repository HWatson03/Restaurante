package res.restaurante.restaurante.ventas;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import res.restaurante.restaurante.config.security.CurrentUser;
import res.restaurante.restaurante.config.security.JwtUser;
import static res.restaurante.restaurante.ventas.VentaDto.*;

@RestController
@RequestMapping("/api/v1/ventas/sucursales/{idSucursal}")
public class VentaController {
    private final VentaService ventas;
    public VentaController(VentaService ventas){this.ventas=ventas;}

    @PostMapping("/pedidos") @ResponseStatus(HttpStatus.CREATED)
    public Pedido crear(Authentication auth,@PathVariable Long idSucursal,@RequestHeader("Idempotency-Key") String key,
                        @Valid @RequestBody PedidoBody body){return ventas.crear(user(auth),idSucursal,
                new PedidoSolicitud(body.canal(),body.lineas().stream().map(l->new LineaSolicitud(l.idProducto(),l.idVarianteProducto(),l.cantidad())).toList()),key);}

    @PutMapping("/pedidos/{idPedido}")
    public Pedido editar(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idPedido,
                         @RequestHeader("Idempotency-Key") String key,@Valid @RequestBody EdicionBody body){return ventas.editar(user(auth),idSucursal,idPedido,
                new PedidoSolicitud(null,body.lineas()==null?null:body.lineas().stream().map(l->l==null?null:new LineaSolicitud(l.idProducto(),l.idVarianteProducto(),l.cantidad())).toList()),key);}

    @GetMapping("/pedidos/{idPedido}")
    public Pedido pedido(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idPedido){return ventas.pedido(user(auth),idSucursal,idPedido);}

    @PostMapping("/pedidos/{idPedido}/cobrar") @ResponseStatus(HttpStatus.CREATED)
    public Venta cobrar(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idPedido,
                        @RequestHeader("Idempotency-Key") String key,@Valid @RequestBody CobroBody body){return ventas.cobrar(user(auth),idSucursal,idPedido,
                new CobroSolicitud(body.pagos().stream().map(p->new PagoSolicitud(p.metodo(),p.monto(),p.qrConfirmado(),p.referencia())).toList(),body.efectivoRecibido(),body.nombreReferencia(),body.paraLlevar(),body.idDespacho(),body.tamanoConfirmado()),key);}

    @GetMapping("/ventas/turno")
    public List<VentaTurno> turno(Authentication auth,@PathVariable Long idSucursal){
        return ventas.turno(user(auth),idSucursal);
    }

    @PostMapping("/ventas/{idVenta}/correcciones-pago")
    public Venta corregir(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idVenta,
                          @RequestHeader("Idempotency-Key") String key,@RequestBody CorreccionSolicitud body){
        return ventas.corregirPago(user(auth),idSucursal,idVenta,body,key);
    }

    @GetMapping("/ventas/{idVenta}")
    public Venta venta(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idVenta){return ventas.venta(user(auth),idSucursal,idVenta);}

    @PostMapping("/ventas/{idVenta}/devoluciones") @ResponseStatus(HttpStatus.CREATED)
    public Devolucion devolver(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idVenta,
            @RequestHeader("Idempotency-Key") String key,@Valid @RequestBody DevolucionBody body){
        return ventas.devolver(user(auth),idSucursal,idVenta,new DevolucionSolicitud(body.lineas().stream()
                .map(l->new LineaDevolucionSolicitud(l.idProducto(),l.idVarianteProducto(),l.cantidad(),l.condicion())).toList(),body.motivo()),key);
    }

    @GetMapping("/devoluciones/{idDevolucion}")
    public Devolucion devolucion(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idDevolucion){return ventas.devolucion(user(auth),idSucursal,idDevolucion);}

    @PostMapping("/consumos-internos/pedido") @ResponseStatus(HttpStatus.CREATED)
    public List<ConsumoInterno> consumoPedido(Authentication auth,@PathVariable Long idSucursal,
            @RequestHeader("Idempotency-Key") String key,@RequestBody List<ConsumoSolicitud> lineas){
        return ventas.consumoPedido(user(auth),idSucursal,lineas,key);
    }

    @PostMapping("/consumos-internos") @ResponseStatus(HttpStatus.CREATED)
    public ConsumoInterno consumo(Authentication auth,@PathVariable Long idSucursal,@RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody ConsumoBody body){return ventas.consumoInterno(user(auth),idSucursal,
                    new ConsumoSolicitud(body.tipo(),body.beneficiario(),body.idProducto(),body.idVarianteProducto(),body.cantidad(),body.motivo()),key);}

    @GetMapping("/consumos-internos/{idConsumo}")
    public ConsumoInterno consumo(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idConsumo){
        return ventas.consultarConsumo(user(auth),idSucursal,idConsumo);
    }

    @GetMapping(value="/ventas/{idVenta}/comprobante",produces="text/plain;charset=UTF-8")
    public ResponseEntity<byte[]> comprobante(Authentication auth,@PathVariable Long idSucursal,@PathVariable Long idVenta){
        Venta sale=ventas.venta(user(auth),idSucursal,idVenta);
        StringBuilder receipt=new StringBuilder("COMPROBANTE INTERNO DE VENTA\n")
                .append("Cliente: ").append(sale.nombreReferencia()==null||sale.nombreReferencia().isBlank()?"........................":sale.nombreReferencia())
                .append("\n").append(sale.paraLlevar()?"PARA LLEVAR":sale.canal()).append(" · PAGADO\n")
                .append("Venta: ").append(sale.idVenta()).append("\nOrden: ").append(sale.numeroOrden()).append("\nFecha: ").append(sale.fechaOperativa())
                .append("\nTotal: Bs ").append(sale.importeTotal()).append("\n\nDETALLE\n");
        for(Linea item:sale.lineas())receipt.append(item.cantidad().stripTrailingZeros().toPlainString()).append(" x ").append(item.producto()).append(" — ")
                .append(item.variante()).append(" = ").append(item.importeTotal()).append("\n");
        receipt.append("\nPAGOS\n");for(Pago payment:sale.pagos())receipt.append(payment.metodo()).append(": ").append(payment.monto()).append("\n");
        if(sale.efectivoRecibido()!=null)receipt.append("Efectivo recibido: Bs ").append(sale.efectivoRecibido())
                .append("\nCambio: Bs ").append(sale.cambio()).append("\n");
        byte[] bytes=receipt.toString().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok().contentType(new MediaType("text","plain",StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename("venta-"+sale.numeroOrden()+".txt").build().toString()).body(bytes);
    }

    private JwtUser user(Authentication auth){return CurrentUser.requerir(auth);}
    public record LineaBody(@NotNull @Positive Long idProducto,@NotNull @Positive Long idVarianteProducto,
                            @NotNull @DecimalMin("0.000001") BigDecimal cantidad){}
    public record PedidoBody(@NotBlank String canal,@NotEmpty @Size(max=100) List<@Valid LineaBody> lineas){}
    public record EdicionBody(@NotEmpty @Size(max=100) List<@Valid LineaBody> lineas){}
    public record PagoBody(@NotBlank String metodo,@NotNull @DecimalMin("0.01") BigDecimal monto,Boolean qrConfirmado,@Size(max=160) String referencia){}
    public record CobroBody(@NotEmpty @Size(max=2) List<@Valid PagoBody> pagos,BigDecimal efectivoRecibido,
            @Size(max=60) String nombreReferencia,boolean paraLlevar,Long idDespacho,boolean tamanoConfirmado){}
    public record ConsumoBody(@NotBlank String tipo,@Size(max=120) String beneficiario,@NotNull @Positive Long idProducto,
            @Positive Long idVarianteProducto,@NotNull @DecimalMin("0.000001") BigDecimal cantidad,@NotBlank @Size(max=240) String motivo){}
    public record LineaDevolucionBody(@NotNull @Positive Long idProducto,@NotNull @Positive Long idVarianteProducto,
            @NotNull @DecimalMin("0.000001") BigDecimal cantidad,@NotBlank String condicion){}
    public record DevolucionBody(@NotEmpty @Size(max=100) List<@Valid LineaDevolucionBody> lineas,@NotBlank @Size(max=240) String motivo){}
}
