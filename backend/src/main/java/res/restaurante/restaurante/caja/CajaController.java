package res.restaurante.restaurante.caja;

import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import res.restaurante.restaurante.config.api.ArchivoEntrada;
import res.restaurante.restaurante.config.security.CurrentUser;

import static res.restaurante.restaurante.caja.CajaDto.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/caja")
public class CajaController {
    private final CajaService caja;
    private final ComprobanteGastoService comprobantes;

    @PostMapping("/sucursales/{idSucursal}/sesiones")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'caja.abrir')")
    public Caja abrir(@PathVariable Long idSucursal, @Valid @RequestBody Abrir r) {
        return caja.abrir(CurrentUser.actual(), idSucursal, r.fondoInicial(), r.idResponsable(), r.idSesionOrigen());
    }

    @GetMapping("/sucursales/{idSucursal}/sesiones")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'gastos.consultar')")
    public List<Caja> listar(@PathVariable Long idSucursal) {
        return caja.listar(CurrentUser.actual(), idSucursal);
    }

    @GetMapping("/sucursales/{idSucursal}/sesiones/{idSesion}")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'gastos.consultar')")
    public Caja obtener(@PathVariable Long idSucursal, @PathVariable Long idSesion) {
        return caja.obtener(CurrentUser.actual(), idSucursal, idSesion);
    }

    @GetMapping("/sucursales/{idSucursal}/turno")
    @PreAuthorize("@permisoAutorizacion.tieneAlgunoEn(#idSucursal, 'gastos.consultar', 'caja.abrir', 'caja.cerrar', 'ventas.cobrar')")
    public Turno turno(@PathVariable Long idSucursal) {
        return caja.turno(CurrentUser.actual(), idSucursal);
    }

    @GetMapping("/sucursales/{idSucursal}/sesiones/{idSesion}/resumen")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'gastos.consultar')")
    public Resumen resumen(@PathVariable Long idSucursal, @PathVariable Long idSesion) {
        return caja.resumen(CurrentUser.actual(), idSucursal, idSesion);
    }

    @PostMapping("/sucursales/{idSucursal}/sesiones/{idSesion}/cerrar")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'caja.cerrar')")
    public Caja cerrar(@PathVariable Long idSucursal, @PathVariable Long idSesion, @Valid @RequestBody Cerrar r) {
        return caja.cerrar(CurrentUser.actual(), idSucursal, idSesion, r.efectivoContado(), r.motivo());
    }

    @PostMapping("/sucursales/{idSucursal}/sesiones/{idSesion}/depositos")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'caja.retiros')")
    public Movimiento depositar(
            @PathVariable Long idSucursal,
            @PathVariable Long idSesion,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody MovimientoRequest r) {
        return caja.efectivo(CurrentUser.actual(), idSucursal, idSesion, "DEPOSITO", r, key);
    }

    @PostMapping("/sucursales/{idSucursal}/sesiones/{idSesion}/retiros")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'caja.retiros')")
    public Movimiento retirar(
            @PathVariable Long idSucursal,
            @PathVariable Long idSesion,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody MovimientoRequest r) {
        return caja.efectivo(CurrentUser.actual(), idSucursal, idSesion, "RETIRO", r, key);
    }

    @PostMapping("/sucursales/{idSucursal}/categorias-gasto")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'gastos.categorias.administrar')")
    public Categoria crearCategoria(@PathVariable Long idSucursal, @Valid @RequestBody CategoriaBody r) {
        return caja.crearCategoria(CurrentUser.actual(), idSucursal, r.nombre());
    }

    @GetMapping("/sucursales/{idSucursal}/categorias-gasto")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'gastos.consultar')")
    public List<Categoria> categorias(@PathVariable Long idSucursal) {
        return caja.categorias(CurrentUser.actual(), idSucursal);
    }

    @PostMapping("/sucursales/{idSucursal}/sesiones/{idSesion}/gastos")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'gastos.registrar')")
    public Gasto gasto(
            @PathVariable Long idSucursal,
            @PathVariable Long idSesion,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody GastoRequest r) {
        return caja.gasto(CurrentUser.actual(), idSucursal, idSesion, r, key);
    }

    @GetMapping("/sucursales/{idSucursal}/gastos")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'gastos.consultar')")
    public List<Gasto> gastos(@PathVariable Long idSucursal) {
        return caja.gastos(CurrentUser.actual(), idSucursal);
    }

    @PostMapping("/sucursales/{idSucursal}/gastos/{idGasto}/corregir")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'gastos.corregir')")
    public Gasto corregir(
            @PathVariable Long idSucursal,
            @PathVariable Long idGasto,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody Motivo r) {
        return caja.corregirGasto(CurrentUser.actual(), idSucursal, idGasto, r.motivo(), key);
    }

    @PostMapping(value = "/sucursales/{idSucursal}/gastos/{idGasto}/comprobantes", consumes = "multipart/form-data")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'gastos.registrar')")
    public List<Comprobante> cargar(
            @PathVariable Long idSucursal,
            @PathVariable Long idGasto,
            @RequestPart("archivos") List<MultipartFile> files) {
        List<ArchivoEntrada> archivos = files.stream()
                .map(f -> new ArchivoEntrada(f.getSize(), f))
                .toList();
        return comprobantes.guardar(CurrentUser.actual(), idSucursal, idGasto, archivos);
    }

    @GetMapping("/sucursales/{idSucursal}/sesiones/{idSesion}/custodias")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'caja.retiros')")
    public List<Custodia> custodias(@PathVariable Long idSucursal, @PathVariable Long idSesion) {
        return caja.custodias(CurrentUser.actual(), idSucursal, idSesion);
    }

    @PostMapping("/sucursales/{idSucursal}/sesiones/{idSesion}/custodias/{idCustodia}/entregas")
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'caja.retiros')")
    public Custodia entregar(
            @PathVariable Long idSucursal,
            @PathVariable Long idSesion,
            @PathVariable Long idCustodia,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody Entrega r) {
        return caja.entregarCustodia(CurrentUser.actual(), idSucursal, idSesion, idCustodia, r.monto(), r.referencia(), key);
    }
}
