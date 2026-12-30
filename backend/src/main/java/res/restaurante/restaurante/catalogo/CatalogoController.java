package res.restaurante.restaurante.catalogo;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import res.restaurante.restaurante.config.api.ArchivoEntrada;
import org.springframework.web.multipart.MultipartFile;

import res.restaurante.restaurante.config.api.PaginacionApi;
import res.restaurante.restaurante.config.security.CurrentUser;
import res.restaurante.restaurante.config.security.JwtUser;

import static res.restaurante.restaurante.catalogo.CatalogoDto.*;

@RestController
@RequestMapping("/api/v1/catalogo")
public class CatalogoController {
    private final CatalogoService catalogo;
    private final RecetaService recetas;
    private final FotoProductoService fotos;

    public CatalogoController(CatalogoService catalogo, RecetaService recetas, FotoProductoService fotos) {
        this.catalogo = catalogo; this.recetas = recetas; this.fotos = fotos;
    }

    @GetMapping("/categorias")
    public List<Categoria> categorias(Authentication auth, @RequestParam Long idSucursal) {
        return catalogo.categorias(principal(auth), idSucursal);
    }
    @PostMapping("/categorias")
    @ResponseStatus(HttpStatus.CREATED)
    public Categoria crearCategoria(Authentication auth, @RequestParam Long idSucursal, @Valid @RequestBody CategoriaSolicitud request) {
        return catalogo.crearCategoria(principal(auth), idSucursal, new CatalogoDto.CategoriaSolicitud(request.nombre(), request.descripcion()));
    }
    @PutMapping("/categorias/{idCategoria}")
    public Categoria editarCategoria(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idCategoria,
                                     @Valid @RequestBody CategoriaSolicitud request) {
        return catalogo.editarCategoria(principal(auth), idSucursal, idCategoria, new CatalogoDto.CategoriaSolicitud(request.nombre(), request.descripcion()));
    }
    @DeleteMapping("/categorias/{idCategoria}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archivarCategoria(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idCategoria) {
        catalogo.archivarCategoria(principal(auth), idSucursal, idCategoria);
    }

    @GetMapping("/proveedores")
    public List<ProveedorVista> proveedores(Authentication auth, @RequestParam Long idSucursal) {
        return catalogo.proveedores(principal(auth), idSucursal);
    }
    @PostMapping("/proveedores")
    @ResponseStatus(HttpStatus.CREATED)
    public ProveedorVista crearProveedor(Authentication auth, @RequestParam Long idSucursal, @Valid @RequestBody ProveedorSolicitud request) {
        return catalogo.crearProveedor(principal(auth), idSucursal, new CatalogoDto.ProveedorSolicitud(request.nombre(), request.contacto(), request.telefono(), request.notas()));
    }
    @PutMapping("/proveedores/{idProveedor}")
    public ProveedorVista editarProveedor(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProveedor,
                                     @Valid @RequestBody ProveedorSolicitud request) {
        return catalogo.editarProveedor(principal(auth), idSucursal, idProveedor, new CatalogoDto.ProveedorSolicitud(request.nombre(), request.contacto(), request.telefono(), request.notas()));
    }
    @DeleteMapping("/proveedores/{idProveedor}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archivarProveedor(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProveedor) {
        catalogo.archivarProveedor(principal(auth), idSucursal, idProveedor);
    }

    @GetMapping("/unidades")
    public List<Unidad> unidades(Authentication auth, @RequestParam Long idSucursal) {
        return catalogo.unidades(principal(auth), idSucursal);
    }
    @PostMapping("/unidades")
    @ResponseStatus(HttpStatus.CREATED)
    public Unidad crearUnidad(Authentication auth, @RequestParam Long idSucursal, @Valid @RequestBody UnidadSolicitud request) {
        return catalogo.crearUnidad(principal(auth), idSucursal, new CatalogoDto.UnidadSolicitud(request.nombre(), request.simbolo(), request.tipo(), request.escala()));
    }
    @PutMapping("/unidades/{idUnidad}")
    public Unidad editarUnidad(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idUnidad,
                               @Valid @RequestBody UnidadSolicitud request) {
        return catalogo.editarUnidad(principal(auth), idSucursal, idUnidad, new CatalogoDto.UnidadSolicitud(request.nombre(), request.simbolo(), request.tipo(), request.escala()));
    }
    @DeleteMapping("/unidades/{idUnidad}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archivarUnidad(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idUnidad) {
        catalogo.archivarUnidad(principal(auth), idSucursal, idUnidad);
    }

    @GetMapping("/productos")
    public PaginacionApi<Producto> productos(Authentication auth, @RequestParam Long idSucursal,
            @RequestParam(defaultValue="0") int pagina, @RequestParam(defaultValue="20") int tamano) {
        Page<Producto> page = catalogo.productos(principal(auth), idSucursal, pagina, tamano);
        return PaginacionApi.desde(page);
    }
    @PostMapping("/productos")
    @ResponseStatus(HttpStatus.CREATED)
    public Producto crearProducto(Authentication auth, @Valid @RequestBody ProductoSolicitud request) {
        return catalogo.crearProductoConPrecios(principal(auth), new CatalogoDto.ProductoSolicitud(request.idSucursal(), request.idCategoriaMenu(),
                request.idUnidadBase(), request.nombre(), request.descripcion(), request.tipo(), request.permiteDevolucion(), request.permiteReposicion(), request.icono()),
                request.precioSalon(), request.precioDelivery());
    }
    @GetMapping("/productos/{idProducto}")
    public Producto producto(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProducto) {
        return catalogo.producto(principal(auth), idSucursal, idProducto);
    }
    @PutMapping("/productos/{idProducto}")
    public Producto editarProducto(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProducto,
                                   @Valid @RequestBody ProductoEdicion request) {
        return catalogo.editarProducto(principal(auth), idSucursal, idProducto, new CatalogoDto.ProductoEdicion(request.idCategoriaMenu(),
                request.idUnidadBase(), request.nombre(), request.descripcion(), request.permiteDevolucion(), request.permiteReposicion(), request.icono()));
    }
    @PatchMapping("/productos/{idProducto}/icono")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cambiarIcono(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProducto,
                             @Valid @RequestBody IconoProductoSolicitud request) {
        catalogo.cambiarIconoProducto(principal(auth), idSucursal, idProducto, request.icono());
    }
    @PatchMapping("/productos/{idProducto}/activo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cambiarActivo(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProducto,
                              @RequestParam boolean activo) {
        catalogo.cambiarEstadoProducto(principal(auth), idSucursal, idProducto, activo);
    }
    @DeleteMapping("/productos/{idProducto}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archivarProducto(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProducto) {
        catalogo.archivarProducto(principal(auth), idSucursal, idProducto);
    }

    @PostMapping("/productos/{idProducto}/variantes")
    @ResponseStatus(HttpStatus.CREATED)
    public Variante crearVariante(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProducto,
                                  @Valid @RequestBody VarianteSolicitud request) {
        return catalogo.crearVariante(principal(auth), idSucursal, idProducto, new CatalogoDto.VarianteSolicitud(request.nombre()));
    }
    @PutMapping("/productos/{idProducto}/variantes/{idVariante}")
    public Variante editarVariante(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProducto,
                                   @PathVariable Long idVariante, @Valid @RequestBody VarianteSolicitud request) {
        return catalogo.editarVariante(principal(auth), idSucursal, idProducto, idVariante, new CatalogoDto.VarianteSolicitud(request.nombre()));
    }
    @DeleteMapping("/productos/{idProducto}/variantes/{idVariante}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archivarVariante(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProducto,
                                 @PathVariable Long idVariante) {
        catalogo.archivarVariante(principal(auth), idSucursal, idProducto, idVariante);
    }
    @PutMapping("/productos/{idProducto}/variantes/{idVariante}/precio")
    public Precio cambiarPrecio(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProducto,
                                @PathVariable Long idVariante, @Valid @RequestBody PrecioSolicitud request) {
        return catalogo.cambiarPrecio(principal(auth), idSucursal, idProducto, idVariante, new CatalogoDto.PrecioSolicitud(request.canal(), request.importe()));
    }
    @GetMapping("/productos/{idProducto}/variantes/{idVariante}/precios")
    public List<Precio> historialPrecios(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProducto,
                                         @PathVariable Long idVariante) {
        return catalogo.historialPrecios(principal(auth), idSucursal, idProducto, idVariante);
    }
    @PatchMapping("/productos/{idProducto}/agotado")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void productoAgotado(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProducto,
                                @Valid @RequestBody DisponibilidadSolicitud request) {
        catalogo.cambiarAgotadoProducto(principal(auth), idSucursal, idProducto, new CatalogoDto.DisponibilidadSolicitud(request.agotado(), request.motivo()));
    }
    @PatchMapping("/productos/{idProducto}/variantes/{idVariante}/agotado")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void varianteAgotada(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProducto,
                                @PathVariable Long idVariante, @Valid @RequestBody DisponibilidadSolicitud request) {
        catalogo.cambiarAgotadoVariante(principal(auth), idSucursal, idProducto, idVariante, new CatalogoDto.DisponibilidadSolicitud(request.agotado(), request.motivo()));
    }

    @GetMapping("/productos/{idProducto}/equivalencias")
    public List<Equivalencia> equivalencias(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProducto) {
        return catalogo.equivalencias(principal(auth), idSucursal, idProducto);
    }
    @PostMapping("/productos/{idProducto}/equivalencias")
    @ResponseStatus(HttpStatus.CREATED)
    public Equivalencia crearEquivalencia(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProducto,
                                          @Valid @RequestBody EquivalenciaSolicitud request) {
        return catalogo.crearEquivalencia(principal(auth), idSucursal, idProducto, new CatalogoDto.EquivalenciaSolicitud(request.idUnidadPresentacion(), request.factorBase(), request.descripcion()));
    }
    @DeleteMapping("/productos/{idProducto}/equivalencias/{idEquivalencia}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archivarEquivalencia(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProducto,
                                     @PathVariable Long idEquivalencia) {
        catalogo.archivarEquivalencia(principal(auth), idSucursal, idProducto, idEquivalencia);
    }

    @GetMapping("/productos/{idProducto}/proveedores")
    public List<ProveedorProducto> proveedoresProducto(Authentication auth, @RequestParam Long idSucursal,
                                                        @PathVariable Long idProducto) {
        return catalogo.proveedoresDeProducto(principal(auth), idSucursal, idProducto);
    }
    @PostMapping("/productos/{idProducto}/proveedores")
    @ResponseStatus(HttpStatus.CREATED)
    public ProveedorProducto asignarProveedor(Authentication auth, @RequestParam Long idSucursal,
                                               @PathVariable Long idProducto,
                                               @Valid @RequestBody ProveedorProductoSolicitud request) {
        return catalogo.asignarProveedor(principal(auth), idSucursal, idProducto, new CatalogoDto.ProveedorProductoSolicitud(request.idProveedor(), request.referencia()));
    }
    @DeleteMapping("/productos/{idProducto}/proveedores/{idProveedor}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitarProveedor(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProducto,
                                @PathVariable Long idProveedor) {
        catalogo.quitarProveedor(principal(auth), idSucursal, idProducto, idProveedor);
    }

    @GetMapping("/productos/{idProducto}/recetas")
    public List<Receta> historialRecetas(Authentication auth, @RequestParam Long idSucursal,
            @PathVariable Long idProducto, @RequestParam(required=false) Long idVarianteProducto) {
        return recetas.historial(principal(auth), idSucursal, idProducto, idVarianteProducto);
    }
    @PostMapping("/productos/{idProducto}/recetas")
    @ResponseStatus(HttpStatus.CREATED)
    public Receta nuevaVersionReceta(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProducto,
                                     @Valid @RequestBody RecetaSolicitud request) {
        return recetas.crearVersion(principal(auth), idSucursal, idProducto, new CatalogoDto.RecetaSolicitud(request.idVarianteProducto(),
                request.instrucciones(), request.componentes().stream()
                        .map(c -> new CatalogoDto.ComponenteSolicitud(c.idProductoInsumo(), c.cantidad())).toList()));
    }

    @PutMapping(value="/productos/{idProducto}/foto", consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public Foto subirFoto(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProducto,
                          @RequestPart("archivo") MultipartFile archivo) {
        return fotos.guardar(principal(auth), idSucursal, idProducto, new ArchivoEntrada(archivo.getSize(), archivo));
    }
    @GetMapping("/productos/{idProducto}/foto")
    public ResponseEntity<byte[]> foto(Authentication auth, @RequestParam Long idSucursal, @PathVariable Long idProducto) {
        FotoProductoService.FotoContenido content = fotos.obtener(principal(auth), idSucursal, idProducto);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(content.tipoContenido()))
                .cacheControl(CacheControl.noStore()).header("X-Content-Type-Options", "nosniff")
                .body(content.contenido());
    }

    private static JwtUser principal(Authentication authentication) {
        return CurrentUser.requerir(authentication);
    }

    public record CategoriaSolicitud(@NotBlank @Size(max=100) String nombre, @Size(max=240) String descripcion) { }
    public record ProveedorSolicitud(@NotBlank @Size(max=140) String nombre, @Size(max=160) String contacto,
            @Size(max=40) String telefono, @Size(max=500) String notas) { }
    public record UnidadSolicitud(@NotBlank @Size(max=80) String nombre, @NotBlank @Size(max=16) String simbolo,
            @NotBlank String tipo, @Min(0) @Max(6) int escala) { }
    public record ProductoSolicitud(@NotNull @Positive Long idSucursal, Long idCategoriaMenu, Long idUnidadBase,
            @NotBlank @Size(max=160) String nombre, @Size(max=600) String descripcion, @NotBlank String tipo,
            boolean permiteDevolucion, boolean permiteReposicion,
            @DecimalMin("0.00") @Digits(integer=10, fraction=2) java.math.BigDecimal precioSalon,
            @DecimalMin("0.00") @Digits(integer=10, fraction=2) java.math.BigDecimal precioDelivery,
            @Size(max=80) String icono) { }
    public record ProductoEdicion(Long idCategoriaMenu, Long idUnidadBase, @NotBlank @Size(max=160) String nombre,
            @Size(max=600) String descripcion, boolean permiteDevolucion, boolean permiteReposicion, @Size(max=80) String icono) { }
    public record IconoProductoSolicitud(@Size(max=80) String icono) { }
    public record VarianteSolicitud(@NotBlank @Size(max=100) String nombre) { }
    public record PrecioSolicitud(@NotBlank String canal, @NotNull @DecimalMin("0.00") java.math.BigDecimal importe) { }
    public record DisponibilidadSolicitud(boolean agotado, @Size(max=240) String motivo) { }
    public record EquivalenciaSolicitud(@NotNull @Positive Long idUnidadPresentacion,
            @NotNull @DecimalMin(value="0.000001") java.math.BigDecimal factorBase, @Size(max=160) String descripcion) { }
    public record ProveedorProductoSolicitud(@NotNull @Positive Long idProveedor, @Size(max=100) String referencia) { }
    public record RecetaSolicitud(Long idVarianteProducto, @Size(max=2000) String instrucciones,
            @NotNull @Size(min=1,max=100) List<@Valid ComponenteSolicitud> componentes) { }
    public record ComponenteSolicitud(@NotNull @Positive Long idProductoInsumo,
            @NotNull @DecimalMin(value="0.000001") java.math.BigDecimal cantidad) { }
}
