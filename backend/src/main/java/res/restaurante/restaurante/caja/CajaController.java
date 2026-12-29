package res.restaurante.restaurante.caja;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import res.restaurante.restaurante.config.api.ArchivoEntrada;
import org.springframework.web.multipart.MultipartFile;
import res.restaurante.restaurante.config.security.CurrentUser;
import res.restaurante.restaurante.config.security.JwtUser;

import static res.restaurante.restaurante.caja.CajaDto.*;

@RestController
@RequestMapping("/api/v1/caja")
    public class CajaController {
    private final CajaService caja;
    private final ComprobanteGastoService comprobantes;

    public CajaController(CajaService caja, ComprobanteGastoService comprobantes) {
        this.caja = caja;
        this.comprobantes = comprobantes;
    }

    @PostMapping("/sucursales/{idSucursal}/sesiones")
    @ResponseStatus(HttpStatus.CREATED)
    public Caja abrir(Authentication a, @PathVariable Long idSucursal, @Valid @RequestBody Abrir r) {
        return caja.abrir(user(a), idSucursal, r.fondoInicial(), r.idResponsable(), r.idSesionOrigen());
    }

    @GetMapping("/sucursales/{idSucursal}/sesiones")
    public List<Caja> listar(Authentication a, @PathVariable Long idSucursal) {
        return caja.listar(user(a), idSucursal);
    }

    @GetMapping("/sucursales/{idSucursal}/sesiones/{idSesion}")
    public Caja obtener(Authentication a, @PathVariable Long idSucursal, @PathVariable Long idSesion) {
        return caja.obtener(user(a), idSucursal, idSesion);
    }

    @GetMapping("/sucursales/{idSucursal}/turno")
    public Turno turno(Authentication a, @PathVariable Long idSucursal) {
        return caja.turno(user(a), idSucursal);
    }

    @GetMapping("/sucursales/{idSucursal}/sesiones/{idSesion}/resumen")
    public Resumen resumen(Authentication a, @PathVariable Long idSucursal, @PathVariable Long idSesion) {
        return caja.resumen(user(a), idSucursal, idSesion);
    }

    @PostMapping("/sucursales/{idSucursal}/sesiones/{idSesion}/cerrar")
    public Caja cerrar(Authentication a, @PathVariable Long idSucursal, @PathVariable Long idSesion, @Valid @RequestBody Cerrar r) {
        return caja.cerrar(user(a), idSucursal, idSesion, r.efectivoContado(), r.motivo());
    }

    @PostMapping("/sucursales/{idSucursal}/sesiones/{idSesion}/depositos")
    @ResponseStatus(HttpStatus.CREATED)
    public Movimiento depositar(Authentication a, @PathVariable Long idSucursal, @PathVariable Long idSesion, @RequestHeader("Idempotency-Key") String key, @Valid @RequestBody CajaDto.MovimientoRequest r) {
        return caja.efectivo(user(a), idSucursal, idSesion, "DEPOSITO", r, key);
    }

    @PostMapping("/sucursales/{idSucursal}/sesiones/{idSesion}/retiros")
    @ResponseStatus(HttpStatus.CREATED)
    public Movimiento retirar(Authentication a, @PathVariable Long idSucursal, @PathVariable Long idSesion, @RequestHeader("Idempotency-Key") String key, @Valid @RequestBody CajaDto.MovimientoRequest r) {
        return caja.efectivo(user(a), idSucursal, idSesion, "RETIRO", r, key);
    }

    @PostMapping("/sucursales/{idSucursal}/categorias-gasto")
    @ResponseStatus(HttpStatus.CREATED)
    public Categoria crearCategoria(Authentication a, @PathVariable Long idSucursal, @Valid @RequestBody CategoriaBody r) {
        return caja.crearCategoria(user(a), idSucursal, r.nombre());
    }

    @GetMapping("/sucursales/{idSucursal}/categorias-gasto")
    public List<Categoria> categorias(Authentication a, @PathVariable Long idSucursal) {
        return caja.categorias(user(a), idSucursal);
    }

    @PostMapping("/sucursales/{idSucursal}/sesiones/{idSesion}/gastos")
    @ResponseStatus(HttpStatus.CREATED)
    public Gasto gasto(Authentication a, @PathVariable Long idSucursal, @PathVariable Long idSesion, @RequestHeader("Idempotency-Key") String key, @Valid @RequestBody GastoBody r) {
        return caja.gasto(user(a), idSucursal, idSesion, new GastoRequest(r.idCategoria(), r.descripcion(), r.monto(), r.metodoPago(), r.idProveedor(), r.idRecepcionInventario(), r.idProducto(), r.cantidadInventario(), r.fechaComprobante()), key);
    }

    @GetMapping("/sucursales/{idSucursal}/gastos")
    public List<Gasto> gastos(Authentication a, @PathVariable Long idSucursal) {
        return caja.gastos(user(a), idSucursal);
    }

    @PostMapping("/sucursales/{idSucursal}/gastos/{idGasto}/corregir")
    public Gasto corregir(Authentication a, @PathVariable Long idSucursal, @PathVariable Long idGasto, @RequestHeader("Idempotency-Key") String key, @Valid @RequestBody Motivo r) {
        return caja.corregirGasto(user(a), idSucursal, idGasto, r.motivo(), key);
    }

    @PostMapping(value = "/sucursales/{idSucursal}/gastos/{idGasto}/comprobantes", consumes = "multipart/form-data")
    @ResponseStatus(HttpStatus.CREATED)
    public List<CajaDto.Comprobante> cargar(Authentication a, @PathVariable Long idSucursal, @PathVariable Long idGasto, @RequestPart("archivos") List<MultipartFile> files) {
        return comprobantes.guardar(user(a), idSucursal, idGasto, files.stream()
                .map(f -> new ArchivoEntrada(f.getSize(), f)).toList());
    }

    @GetMapping("/sucursales/{idSucursal}/sesiones/{idSesion}/custodias")
    public List<Custodia> custodias(Authentication a, @PathVariable Long idSucursal, @PathVariable Long idSesion) {
        return caja.custodias(user(a), idSucursal, idSesion);
    }

    @PostMapping("/sucursales/{idSucursal}/sesiones/{idSesion}/custodias/{idCustodia}/entregas")
    public Custodia entregar(Authentication a, @PathVariable Long idSucursal, @PathVariable Long idSesion, @PathVariable Long idCustodia, @RequestHeader("Idempotency-Key") String key, @Valid @RequestBody Entrega r) {
        return caja.entregarCustodia(user(a), idSucursal, idSesion, idCustodia, r.monto(), r.referencia(), key);
    }

    private JwtUser user(Authentication a) {
        return CurrentUser.requerir(a);
    }

    public record Abrir(@NotNull @DecimalMin("0.00") BigDecimal fondoInicial, @Positive Long idResponsable,
                        @Positive Long idSesionOrigen) {
    }

    public record Cerrar(@NotNull @DecimalMin("0.00") BigDecimal efectivoContado, @Size(max = 240) String motivo) {
    }

    public record CategoriaBody(@NotBlank @Size(max = 100) String nombre) {
    }

    public record GastoBody(@NotNull @Positive Long idCategoria, @NotBlank @Size(max = 240) String descripcion,
                            @NotNull @DecimalMin("0.01") BigDecimal monto, @NotBlank String metodoPago,
                            @Positive Long idProveedor, @Positive Long idRecepcionInventario, @Positive Long idProducto,
                            @DecimalMin("0.000001") BigDecimal cantidadInventario,
                            java.time.LocalDate fechaComprobante) {
    }

    public record Motivo(@NotBlank @Size(max = 240) String motivo) {
    }

    public record Entrega(@NotNull @DecimalMin("0.01") BigDecimal monto, @NotBlank @Size(max = 160) String referencia) {
    }
}
