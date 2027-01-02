package res.restaurante.restaurante.catalogo;

import java.util.List;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import res.restaurante.restaurante.config.api.ArchivoEntrada;
import res.restaurante.restaurante.config.api.PaginacionApi;
import res.restaurante.restaurante.config.security.CurrentUser;

import static res.restaurante.restaurante.catalogo.CatalogoDto.Categoria;
import static res.restaurante.restaurante.catalogo.CatalogoDto.Equivalencia;
import static res.restaurante.restaurante.catalogo.CatalogoDto.Foto;
import static res.restaurante.restaurante.catalogo.CatalogoDto.Precio;
import static res.restaurante.restaurante.catalogo.CatalogoDto.Producto;
import static res.restaurante.restaurante.catalogo.CatalogoDto.ProveedorProducto;
import static res.restaurante.restaurante.catalogo.CatalogoDto.ProveedorVista;
import static res.restaurante.restaurante.catalogo.CatalogoDto.Receta;
import static res.restaurante.restaurante.catalogo.CatalogoDto.Unidad;
import static res.restaurante.restaurante.catalogo.CatalogoDto.Variante;
import static res.restaurante.restaurante.catalogo.CatalogoRequests.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/catalogo")
public class CatalogoController {
    private final CatalogoService catalogo;
    private final RecetaService recetas;
    private final FotoProductoService fotos;

    /* ---------- Categorías ---------- */

    @GetMapping("/categorias")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'menu.consultar')")
    public List<Categoria> categorias(@RequestParam Long idSucursal) {
        return catalogo.categorias(CurrentUser.actual(), idSucursal);
    }

    @PostMapping("/categorias")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'menu.editar')")
    public Categoria crearCategoria(@RequestParam Long idSucursal, @Valid @RequestBody CategoriaSolicitud request) {
        return catalogo.crearCategoria(CurrentUser.actual(), idSucursal, request.aDto());
    }

    @PutMapping("/categorias/{idCategoria}")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'menu.editar')")
    public Categoria editarCategoria(
            @RequestParam Long idSucursal,
            @PathVariable Long idCategoria,
            @Valid @RequestBody CategoriaSolicitud request) {
        return catalogo.editarCategoria(CurrentUser.actual(), idSucursal, idCategoria, request.aDto());
    }

    @DeleteMapping("/categorias/{idCategoria}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'menu.editar')")
    public void archivarCategoria(@RequestParam Long idSucursal, @PathVariable Long idCategoria) {
        catalogo.archivarCategoria(CurrentUser.actual(), idSucursal, idCategoria);
    }

    /* ---------- Proveedores ---------- */

    @GetMapping("/proveedores")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'catalogos.consultar')")
    public List<ProveedorVista> proveedores(@RequestParam Long idSucursal) {
        return catalogo.proveedores(CurrentUser.actual(), idSucursal);
    }

    @PostMapping("/proveedores")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'proveedores.administrar')")
    public ProveedorVista crearProveedor(@RequestParam Long idSucursal, @Valid @RequestBody ProveedorSolicitud request) {
        return catalogo.crearProveedor(CurrentUser.actual(), idSucursal, request.aDto());
    }

    @PutMapping("/proveedores/{idProveedor}")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'proveedores.administrar')")
    public ProveedorVista editarProveedor(
            @RequestParam Long idSucursal,
            @PathVariable Long idProveedor,
            @Valid @RequestBody ProveedorSolicitud request) {
        return catalogo.editarProveedor(CurrentUser.actual(), idSucursal, idProveedor, request.aDto());
    }

    @DeleteMapping("/proveedores/{idProveedor}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'proveedores.administrar')")
    public void archivarProveedor(@RequestParam Long idSucursal, @PathVariable Long idProveedor) {
        catalogo.archivarProveedor(CurrentUser.actual(), idSucursal, idProveedor);
    }

    /* ---------- Unidades ---------- */

    @GetMapping("/unidades")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'catalogos.consultar')")
    public List<Unidad> unidades(@RequestParam Long idSucursal) {
        return catalogo.unidades(CurrentUser.actual(), idSucursal);
    }

    @PostMapping("/unidades")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'unidades.administrar')")
    public Unidad crearUnidad(@RequestParam Long idSucursal, @Valid @RequestBody UnidadSolicitud request) {
        return catalogo.crearUnidad(CurrentUser.actual(), idSucursal, request.aDto());
    }

    @PutMapping("/unidades/{idUnidad}")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'unidades.administrar')")
    public Unidad editarUnidad(
            @RequestParam Long idSucursal,
            @PathVariable Long idUnidad,
            @Valid @RequestBody UnidadSolicitud request) {
        return catalogo.editarUnidad(CurrentUser.actual(), idSucursal, idUnidad, request.aDto());
    }

    @DeleteMapping("/unidades/{idUnidad}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'unidades.administrar')")
    public void archivarUnidad(@RequestParam Long idSucursal, @PathVariable Long idUnidad) {
        catalogo.archivarUnidad(CurrentUser.actual(), idSucursal, idUnidad);
    }

    /* ---------- Productos ---------- */

    @GetMapping("/productos")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'menu.consultar')")
    public PaginacionApi<Producto> productos(
            @RequestParam Long idSucursal,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamano) {
        Page<Producto> page = catalogo.productos(CurrentUser.actual(), idSucursal, pagina, tamano);
        return PaginacionApi.desde(page);
    }

    @PostMapping("/productos")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#request.idSucursal(), 'menu.editar')")
    public Producto crearProducto(@Valid @RequestBody ProductoSolicitud request) {
        return catalogo.crearProductoConPrecios(
                CurrentUser.actual(), request.aDto(), request.precioSalon(), request.precioDelivery());
    }

    @GetMapping("/productos/{idProducto}")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'menu.consultar')")
    public Producto producto(@RequestParam Long idSucursal, @PathVariable Long idProducto) {
        return catalogo.producto(CurrentUser.actual(), idSucursal, idProducto);
    }

    @PutMapping("/productos/{idProducto}")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'menu.editar')")
    public Producto editarProducto(
            @RequestParam Long idSucursal,
            @PathVariable Long idProducto,
            @Valid @RequestBody ProductoEdicion request) {
        return catalogo.editarProducto(CurrentUser.actual(), idSucursal, idProducto, request.aDto());
    }

    @PatchMapping("/productos/{idProducto}/icono")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'menu.editar')")
    public void cambiarIcono(
            @RequestParam Long idSucursal,
            @PathVariable Long idProducto,
            @Valid @RequestBody IconoProductoSolicitud request) {
        catalogo.cambiarIconoProducto(CurrentUser.actual(), idSucursal, idProducto, request.icono());
    }

    @PatchMapping("/productos/{idProducto}/activo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'menu.editar')")
    public void cambiarActivo(
            @RequestParam Long idSucursal,
            @PathVariable Long idProducto,
            @RequestParam boolean activo) {
        catalogo.cambiarEstadoProducto(CurrentUser.actual(), idSucursal, idProducto, activo);
    }

    @DeleteMapping("/productos/{idProducto}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'menu.editar')")
    public void archivarProducto(@RequestParam Long idSucursal, @PathVariable Long idProducto) {
        catalogo.archivarProducto(CurrentUser.actual(), idSucursal, idProducto);
    }

    /* ---------- Variantes, precios y disponibilidad ---------- */

    @PostMapping("/productos/{idProducto}/variantes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'menu.editar')")
    public Variante crearVariante(
            @RequestParam Long idSucursal,
            @PathVariable Long idProducto,
            @Valid @RequestBody VarianteSolicitud request) {
        return catalogo.crearVariante(CurrentUser.actual(), idSucursal, idProducto, request.aDto());
    }

    @PutMapping("/productos/{idProducto}/variantes/{idVariante}")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'menu.editar')")
    public Variante editarVariante(
            @RequestParam Long idSucursal,
            @PathVariable Long idProducto,
            @PathVariable Long idVariante,
            @Valid @RequestBody VarianteSolicitud request) {
        return catalogo.editarVariante(CurrentUser.actual(), idSucursal, idProducto, idVariante, request.aDto());
    }

    @DeleteMapping("/productos/{idProducto}/variantes/{idVariante}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'menu.editar')")
    public void archivarVariante(
            @RequestParam Long idSucursal,
            @PathVariable Long idProducto,
            @PathVariable Long idVariante) {
        catalogo.archivarVariante(CurrentUser.actual(), idSucursal, idProducto, idVariante);
    }

    @PutMapping("/productos/{idProducto}/variantes/{idVariante}/precio")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'menu.precios.editar')")
    public Precio cambiarPrecio(
            @RequestParam Long idSucursal,
            @PathVariable Long idProducto,
            @PathVariable Long idVariante,
            @Valid @RequestBody PrecioSolicitud request) {
        return catalogo.cambiarPrecio(CurrentUser.actual(), idSucursal, idProducto, idVariante, request.aDto());
    }

    @GetMapping("/productos/{idProducto}/variantes/{idVariante}/precios")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'menu.precios.editar')")
    public List<Precio> historialPrecios(
            @RequestParam Long idSucursal,
            @PathVariable Long idProducto,
            @PathVariable Long idVariante) {
        return catalogo.historialPrecios(CurrentUser.actual(), idSucursal, idProducto, idVariante);
    }

    @PatchMapping("/productos/{idProducto}/agotado")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'menu.agotados.editar')")
    public void productoAgotado(
            @RequestParam Long idSucursal,
            @PathVariable Long idProducto,
            @Valid @RequestBody DisponibilidadSolicitud request) {
        catalogo.cambiarAgotadoProducto(CurrentUser.actual(), idSucursal, idProducto, request.aDto());
    }

    @PatchMapping("/productos/{idProducto}/variantes/{idVariante}/agotado")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permisoAutorizacion.tieneEn(#idSucursal, 'menu.agotados.editar')")
    public void varianteAgotada(
            @RequestParam Long idSucursal,
            @PathVariable Long idProducto,
            @PathVariable Long idVariante,
            @Valid @RequestBody DisponibilidadSolicitud request) {
        catalogo.cambiarAgotadoVariante(CurrentUser.actual(), idSucursal, idProducto, idVariante, request.aDto());
    }

    /* ---------- Equivalencias, proveedores de producto, recetas y fotos ---------- */

    @GetMapping("/productos/{idProducto}/equivalencias")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'unidades.administrar')")
    public List<Equivalencia> equivalencias(@RequestParam Long idSucursal, @PathVariable Long idProducto) {
        return catalogo.equivalencias(CurrentUser.actual(), idSucursal, idProducto);
    }

    @PostMapping("/productos/{idProducto}/equivalencias")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'unidades.administrar')")
    public Equivalencia crearEquivalencia(
            @RequestParam Long idSucursal,
            @PathVariable Long idProducto,
            @Valid @RequestBody EquivalenciaSolicitud request) {
        return catalogo.crearEquivalencia(CurrentUser.actual(), idSucursal, idProducto, request.aDto());
    }

    @DeleteMapping("/productos/{idProducto}/equivalencias/{idEquivalencia}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'unidades.administrar')")
    public void archivarEquivalencia(
            @RequestParam Long idSucursal,
            @PathVariable Long idProducto,
            @PathVariable Long idEquivalencia) {
        catalogo.archivarEquivalencia(CurrentUser.actual(), idSucursal, idProducto, idEquivalencia);
    }

    @GetMapping("/productos/{idProducto}/proveedores")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'catalogos.consultar')")
    public List<ProveedorProducto> proveedoresProducto(@RequestParam Long idSucursal, @PathVariable Long idProducto) {
        return catalogo.proveedoresDeProducto(CurrentUser.actual(), idSucursal, idProducto);
    }

    @PostMapping("/productos/{idProducto}/proveedores")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'proveedores.administrar')")
    public ProveedorProducto asignarProveedor(
            @RequestParam Long idSucursal,
            @PathVariable Long idProducto,
            @Valid @RequestBody ProveedorProductoSolicitud request) {
        return catalogo.asignarProveedor(CurrentUser.actual(), idSucursal, idProducto, request.aDto());
    }

    @DeleteMapping("/productos/{idProducto}/proveedores/{idProveedor}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'proveedores.administrar')")
    public void quitarProveedor(
            @RequestParam Long idSucursal,
            @PathVariable Long idProducto,
            @PathVariable Long idProveedor) {
        catalogo.quitarProveedor(CurrentUser.actual(), idSucursal, idProducto, idProveedor);
    }

    @GetMapping("/productos/{idProducto}/recetas")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'recetas.consultar')")
    public List<Receta> historialRecetas(
            @RequestParam Long idSucursal,
            @PathVariable Long idProducto,
            @RequestParam(required = false) Long idVarianteProducto) {
        return recetas.historial(CurrentUser.actual(), idSucursal, idProducto, idVarianteProducto);
    }

    @PostMapping("/productos/{idProducto}/recetas")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("@permisoAutorizacion.tieneAlgunoEnOGlobal(#idSucursal, 'recetas.crear', 'recetas.editar')")
    public Receta nuevaVersionReceta(
            @RequestParam Long idSucursal,
            @PathVariable Long idProducto,
            @Valid @RequestBody RecetaSolicitud request) {
        return recetas.crearVersion(CurrentUser.actual(), idSucursal, idProducto, request.aDto());
    }

    @PutMapping(value = "/productos/{idProducto}/foto", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'menu.editar')")
    public Foto subirFoto(
            @RequestParam Long idSucursal,
            @PathVariable Long idProducto,
            @RequestPart("archivo") MultipartFile archivo) {
        return fotos.guardar(CurrentUser.actual(), idSucursal, idProducto, new ArchivoEntrada(archivo.getSize(), archivo));
    }

    @GetMapping("/productos/{idProducto}/foto")
    @PreAuthorize("@permisoAutorizacion.tieneEnOGlobal(#idSucursal, 'menu.consultar')")
    public ResponseEntity<byte[]> foto(@RequestParam Long idSucursal, @PathVariable Long idProducto) {
        FotoProductoService.FotoContenido content = fotos.obtener(CurrentUser.actual(), idSucursal, idProducto);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(content.tipoContenido()))
                .cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .body(content.contenido());
    }
}
