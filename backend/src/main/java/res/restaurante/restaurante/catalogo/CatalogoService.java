package res.restaurante.restaurante.catalogo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.catalogo.entidad.*;
import res.restaurante.restaurante.catalogo.repositorio.*;
import res.restaurante.restaurante.config.security.JwtUser;

import static res.restaurante.restaurante.catalogo.CatalogoDto.*;

@Service
@RequiredArgsConstructor
public class CatalogoService {
    private final ProductoCatalogoRepository productos;
    private final VarianteProductoRepository variantes;
    private final EquivalenciaProductoRepository equivalencias;
    private final DisponibilidadMenuRepository disponibilidades;
    private final ComponenteRecetaRepository componentesReceta;
    private final CategoriaService categoriaService;
    private final ConsultaCatalogoService consultaCatalogoService;
    private final EquivalenciaService equivalenciaService;
    private final PrecioService precioService;
    private final ProveedorService proveedorService;
    private final UnidadService unidadService;
    private final VarianteService varianteService;

    private static final String VARIANTE_UNICA = "Regular";

    private static final Set<String> TIPOS_PRODUCTO = Set.of("PLATO", "INSUMO", "PRODUCTO", "EXTRA", "COMBO");
    private static final Set<String> ICONOS_PRODUCTO = Set.of(
            "mdi:bottle-soda-classic-outline", "mdi:cup-outline", "lucide:coffee",
            "lucide:cup-soda", "lucide:glass-water", "lucide:beer",
            "lucide:wine", "lucide:martini", "lucide:bottle-wine",
            "mdi:tea-outline",
            "lucide:beef", "lucide:drumstick", "lucide:fish",
            "lucide:ham", "lucide:shrimp", "lucide:fish-symbol",
            "mdi:food-turkey", "mdi:sausage",
            "lucide:carrot", "lucide:leaf", "lucide:apple",
            "lucide:banana", "lucide:cherry", "lucide:citrus",
            "lucide:grape", "lucide:salad", "lucide:sprout",
            "lucide:leafy-green", "mdi:mushroom-outline", "mdi:fruit-pineapple",
            "lucide:wheat", "lucide:croissant", "lucide:sandwich",
            "lucide:pizza", "lucide:bean", "mdi:rice",
            "mdi:pasta", "mdi:bread-slice-outline",
            "lucide:milk", "lucide:egg", "lucide:egg-fried",
            "lucide:cookie", "lucide:ice-cream-bowl", "lucide:ice-cream-cone",
            "lucide:cake", "lucide:cake-slice", "lucide:candy",
            "lucide:donut",
            "lucide:nut", "lucide:droplets", "mdi:shaker-outline",
            "mdi:bottle-tonic-outline", "mdi:peanut-outline", "mdi:chili-mild",
            "lucide:package", "lucide:boxes", "lucide:utensils",
            "lucide:utensils-crossed", "lucide:cooking-pot", "lucide:soup",
            "lucide:chef-hat", "lucide:container", "lucide:shopping-bag",
            "lucide:box",
            "lucide:spray-can", "lucide:brush-cleaning", "lucide:soap-dispenser-droplet",
            "lucide:bubbles", "lucide:recycle", "lucide:trash-2",
            "mdi:broom", "mdi:paper-roll-outline");

    static String validarIcono(String icono) {
        if (icono == null || icono.isBlank()) return null;
        String valor = icono.trim();
        if (!ICONOS_PRODUCTO.contains(valor)) solicitudInvalida("Selecciona un icono válido para el artículo");
        return valor;
    }

    @Transactional(readOnly = true)
    public List<Categoria> categorias(JwtUser actor, Long idSucursal) {
        return categoriaService.categorias(actor, idSucursal);
    }

    @Transactional
    public Categoria crearCategoria(JwtUser actor, Long idSucursal, CategoriaSolicitud request) {
        return categoriaService.crearCategoria(actor, idSucursal, request);
    }

    @Transactional
    public Categoria editarCategoria(JwtUser actor, Long idSucursal, Long idCategoria, CategoriaSolicitud request) {
        return categoriaService.editarCategoria(actor, idSucursal, idCategoria, request);
    }

    @Transactional
    public void archivarCategoria(JwtUser actor, Long idSucursal, Long idCategoria) {
        categoriaService.archivarCategoria(actor, idSucursal, idCategoria);
    }

    @Transactional(readOnly = true)
    public List<ProveedorVista> proveedores(JwtUser actor, Long idSucursal) {
        return proveedorService.proveedores(actor, idSucursal);
    }

    @Transactional
    public ProveedorVista crearProveedor(JwtUser actor, Long idSucursal, ProveedorSolicitud request) {
        return proveedorService.crearProveedor(actor, idSucursal, request);
    }

    @Transactional
    public ProveedorVista editarProveedor(JwtUser actor, Long idSucursal, Long idProveedor, ProveedorSolicitud request) {
        return proveedorService.editarProveedor(actor, idSucursal, idProveedor, request);
    }

    @Transactional
    public void archivarProveedor(JwtUser actor, Long idSucursal, Long idProveedor) {
        proveedorService.archivarProveedor(actor, idSucursal, idProveedor);
    }

    @Transactional(readOnly = true)
    public List<Unidad> unidades(JwtUser actor, Long idSucursal) {
        return unidadService.unidades(actor, idSucursal);
    }

    @Transactional
    public Unidad crearUnidad(JwtUser actor, Long idSucursal, UnidadSolicitud request) {
        return unidadService.crearUnidad(actor, idSucursal, request);
    }

    @Transactional
    public Unidad editarUnidad(JwtUser actor, Long idSucursal, Long idUnidad, UnidadSolicitud request) {
        return unidadService.editarUnidad(actor, idSucursal, idUnidad, request);
    }

    @Transactional
    public void archivarUnidad(JwtUser actor, Long idSucursal, Long idUnidad) {
        unidadService.archivarUnidad(actor, idSucursal, idUnidad);
    }

    @Transactional(readOnly = true)
    public Page<Producto> productos(JwtUser actor, Long idSucursal, int pagina, int tamano) {
        consultaCatalogoService.autorizar(actor, idSucursal, "menu.consultar", true);
        validarPaginacion(pagina, tamano);
        return productos.findAllByIdSucursalAndArchivadoFalseOrderByNombreAsc(idSucursal, PageRequest.of(pagina, tamano))
                .map(consultaCatalogoService::productoDto);
    }

    @Transactional(readOnly = true)
    public Producto producto(JwtUser actor, Long idSucursal, Long idProducto) {
        consultaCatalogoService.autorizar(actor, idSucursal, "menu.consultar", true);
        return consultaCatalogoService.productoDto(consultaCatalogoService.productoVigente(idSucursal, idProducto));
    }

    @Transactional
    public Producto crearProducto(JwtUser actor, ProductoSolicitud request) {
        Long branch = request.idSucursal();
        consultaCatalogoService.autorizar(actor, branch, "menu.editar", true);
        String tipo = request.tipo() == null ? "" : request.tipo().trim().toUpperCase();
        if (!TIPOS_PRODUCTO.contains(tipo)) solicitudInvalida("Tipo de producto inválido");
        String nombre = texto(request.nombre(), 160, "Nombre de producto");
        if (productos.existsByIdSucursalAndTipoAndNombreIgnoreCaseAndArchivadoFalse(branch, tipo, nombre)) conflicto("Ya existe un producto de ese tipo con ese nombre en la sucursal");
        validarReglasDevolucion(request.permiteDevolucion(), request.permiteReposicion());
        if (request.idCategoriaMenu() != null) categoriaService.categoria(branch, request.idCategoriaMenu());
        if (request.idUnidadBase() != null) unidadService.unidad(branch, request.idUnidadBase());
        if ("INSUMO".equals(tipo) && request.idUnidadBase() == null) solicitudInvalida("Un insumo requiere unidad base");
        String icono = validarIcono(request.icono());
        var saved = productos.save(new ProductoCatalogo(branch, request.idCategoriaMenu(), request.idUnidadBase(), nombre,
                opcional(request.descripcion(), 600), tipo, request.permiteDevolucion(), request.permiteReposicion()));
        saved.cambiarIcono(icono);
        return consultaCatalogoService.productoDto(saved);
    }

    /**
     * Alta de un producto de menú con su precio en una sola operación atómica. Crea la variante única
     * "Regular" (la venta necesita una variante para tomar el precio), fija el precio de salón y, si se
     * indica, el de delivery. Sin receta: el plato se vende sin descontar insumos, como ya indica la
     * pantalla de recetas. Si no se indica precio, se comporta como {@link #crearProducto}.
     */
    @Transactional
    public Producto crearProductoConPrecios(JwtUser actor, ProductoSolicitud request,
            BigDecimal precioSalon, BigDecimal precioDelivery) {
        if (precioSalon == null) {
            if (precioDelivery != null) solicitudInvalida("Indique el precio de salón antes del precio de delivery");
            return crearProducto(actor, request);
        }
        String tipo = request.tipo() == null ? "" : request.tipo().trim().toUpperCase();
        if ("INSUMO".equals(tipo)) solicitudInvalida("Los insumos no se venden; no reciben precio de menú");
        Producto producto = crearProducto(actor, request);
        Long branch = request.idSucursal();
        Variante variante = varianteService.crearVariante(actor, branch, producto.idProducto(), new VarianteSolicitud(VARIANTE_UNICA));
        precioService.cambiarPrecio(actor, branch, producto.idProducto(), variante.idVarianteProducto(), new PrecioSolicitud("SALON", precioSalon));
        if (precioDelivery != null) {
            precioService.cambiarPrecio(actor, branch, producto.idProducto(), variante.idVarianteProducto(), new PrecioSolicitud("DELIVERY", precioDelivery));
        }
        return producto(actor, branch, producto.idProducto());
    }

    public void validarProductoImportacion(Long branch,String type,String name) {
        if(!TIPOS_PRODUCTO.contains(type)) solicitudInvalida("Tipo de producto inválido: "+type);
        texto(name,160,"Nombre de producto");
        productos.findAllByIdSucursalAndArchivadoFalseOrderByNombreAsc(branch).stream()
                .filter(p->p.getTipo().equals(type)&&normalizarNombre(p.getNombre()).equals(normalizarNombre(name)))
                .findFirst(); // Coincidencia del mismo tipo se reutiliza; otros tipos son independientes.
    }

    public Long buscarProductoImportacion(Long branch,String type,String name) {
        return productos.findAllByIdSucursalAndArchivadoFalseOrderByNombreAsc(branch).stream()
                .filter(p->p.getTipo().equals(type)&&normalizarNombre(p.getNombre()).equals(normalizarNombre(name)))
                .map(ProductoCatalogo::getIdProducto).findFirst().orElse(null);
    }

    public Long buscarProductoNombreImportacion(Long branch,String name) {
        return productos.findAllByIdSucursalAndArchivadoFalseOrderByNombreAsc(branch).stream()
                .filter(p->normalizarNombre(p.getNombre()).equals(normalizarNombre(name)))
                .map(ProductoCatalogo::getIdProducto).findFirst().orElseThrow(()->noEncontrado("Producto no encontrado: "+name));
    }

    public Producto importarProducto(JwtUser actor,Long branch,ProductoSolicitud request) {
        Long existing=buscarProductoImportacion(branch,request.tipo(),request.nombre());
        if(existing==null)return crearProducto(actor,request);
        consultaCatalogoService.autorizar(actor,branch,"menu.editar",true);
        return consultaCatalogoService.productoDto(consultaCatalogoService.productoVigente(branch,existing));
    }

    public Long buscarVarianteImportacion(Long product,String name) {
        return variantes.findAllByIdProductoOrderByNombreAsc(product).stream()
                .filter(v->normalizarNombre(v.getNombre()).equals(normalizarNombre(name)))
                .map(VarianteProducto::getIdVarianteProducto).findFirst().orElse(null);
    }

    public Variante importarVariante(JwtUser actor,Long branch,Long product,String name) {
        Long id=buscarVarianteImportacion(product,name);
        return id==null?varianteService.crearVariante(actor,branch,product,new VarianteSolicitud(name)):consultaCatalogoService.varianteDto(variantes.findById(id).orElseThrow());
    }

    public Precio importarPrecio(JwtUser actor,Long branch,Long product,Long variant,String channel,BigDecimal amount) {
        return precioService.cambiarPrecio(actor,branch,product,variant,new PrecioSolicitud(channel,amount));
    }

    static String normalizarNombre(String value){return value.trim().toLowerCase(java.util.Locale.ROOT);}

    @Transactional
    public Producto editarProducto(JwtUser actor, Long idSucursal, Long idProducto, ProductoEdicion request) {
        consultaCatalogoService.autorizar(actor, idSucursal, "menu.editar", true);
        ProductoCatalogo entity = consultaCatalogoService.productoVigente(idSucursal, idProducto);
        validarReglasDevolucion(request.permiteDevolucion(), request.permiteReposicion());
        if (request.idCategoriaMenu() != null) categoriaService.categoria(idSucursal, request.idCategoriaMenu());
        if (request.idUnidadBase() != null) unidadService.unidad(idSucursal, request.idUnidadBase());
        if ("INSUMO".equals(entity.getTipo()) && request.idUnidadBase() == null) solicitudInvalida("Un insumo requiere unidad base");
        if (!java.util.Objects.equals(entity.getIdUnidadBase(), request.idUnidadBase())
                && (componentesReceta.existsByIdProductoInsumo(idProducto) || equivalencias.existsByIdProductoAndActivaTrue(idProducto)))
            conflicto("La unidad base ya está referenciada por recetas o equivalencias; conserve su historial");
        String nombre = texto(request.nombre(), 160, "Nombre de producto");
        if (!entity.getNombre().equalsIgnoreCase(nombre) && productos.existsByIdSucursalAndTipoAndNombreIgnoreCaseAndArchivadoFalse(idSucursal, entity.getTipo(), nombre)) conflicto("Ya existe un producto de ese tipo con ese nombre en la sucursal");
        entity.actualizar(request.idCategoriaMenu(), request.idUnidadBase(), nombre, opcional(request.descripcion(), 600),
                request.permiteDevolucion(), request.permiteReposicion());
        entity.cambiarIcono(validarIcono(request.icono()));
        return consultaCatalogoService.productoDto(entity);
    }

    @Transactional
    public void cambiarIconoProducto(JwtUser actor, Long idSucursal, Long idProducto, String icono) {
        consultaCatalogoService.autorizar(actor, idSucursal, "menu.editar", true);
        ProductoCatalogo entity = consultaCatalogoService.productoVigente(idSucursal, idProducto);
        entity.cambiarIcono(validarIcono(icono));
    }

    @Transactional
    public void cambiarEstadoProducto(JwtUser actor, Long idSucursal, Long idProducto, boolean activo) {
        consultaCatalogoService.autorizar(actor, idSucursal, "menu.editar", true);
        consultaCatalogoService.productoVigente(idSucursal, idProducto).cambiarActivo(activo);
    }

    @Transactional
    public void archivarProducto(JwtUser actor, Long idSucursal, Long idProducto) {
        consultaCatalogoService.autorizar(actor, idSucursal, "menu.editar", true);
        consultaCatalogoService.productoVigente(idSucursal, idProducto).archivar();
    }

    @Transactional
    public Variante crearVariante(JwtUser actor, Long idSucursal, Long idProducto, VarianteSolicitud request) {
        return varianteService.crearVariante(actor, idSucursal, idProducto, request);
    }

    @Transactional
    public Variante editarVariante(JwtUser actor, Long idSucursal, Long idProducto, Long idVariante, VarianteSolicitud request) {
        return varianteService.editarVariante(actor, idSucursal, idProducto, idVariante, request);
    }

    @Transactional
    public void archivarVariante(JwtUser actor, Long idSucursal, Long idProducto, Long idVariante) {
        varianteService.archivarVariante(actor, idSucursal, idProducto, idVariante);
    }

    @Transactional
    public Precio cambiarPrecio(JwtUser actor, Long idSucursal, Long idProducto, Long idVariante, PrecioSolicitud request) {
        return precioService.cambiarPrecio(actor, idSucursal, idProducto, idVariante, request);
    }

    @Transactional(readOnly = true)
    public List<Precio> historialPrecios(JwtUser actor, Long idSucursal, Long idProducto, Long idVariante) {
        return precioService.historialPrecios(actor, idSucursal, idProducto, idVariante);
    }

    @Transactional
    public void cambiarAgotadoProducto(JwtUser actor, Long idSucursal, Long idProducto, DisponibilidadSolicitud request) {
        consultaCatalogoService.autorizar(actor, idSucursal, "menu.agotados.editar", false);
        ProductoCatalogo producto = consultaCatalogoService.productoVigente(idSucursal, idProducto);
        disponibilidades.bloquearCambiosDisponibilidad();
        DisponibilidadMenu d = disponibilidades.findByIdProducto(idProducto).orElseGet(() ->
                disponibilidades.save(new DisponibilidadMenu(idProducto, null, request.agotado(), opcional(request.motivo(), 240))));
        if (d.getIdDisponibilidadMenu() != null) d.actualizar(request.agotado(), opcional(request.motivo(), 240));
    }

    @Transactional
    public void cambiarAgotadoVariante(JwtUser actor, Long idSucursal, Long idProducto, Long idVariante, DisponibilidadSolicitud request) {
        varianteService.cambiarAgotadoVariante(actor, idSucursal, idProducto, idVariante, request);
    }

    /** Regla común que el flujo de ventas debe ejecutar antes de confirmar una línea del menú. */
    @Transactional(readOnly = true)
    public void validarDisponibleParaVenta(Long idSucursal, Long idProducto, Long idVariante) {
        ProductoCatalogo producto = consultaCatalogoService.productoVigente(idSucursal, idProducto);
        if (!producto.isActivo()) throw new ResponseStatusException(HttpStatus.CONFLICT, "El producto está inactivo");
        if (disponibilidades.findByIdProducto(idProducto).map(DisponibilidadMenu::isAgotado).orElse(false))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El producto está marcado como agotado");
        if (idVariante != null) {
            VarianteProducto seleccionada = consultaCatalogoService.variante(idSucursal, idProducto, idVariante);
            if (disponibilidades.findByIdVarianteProducto(seleccionada.getIdVarianteProducto())
                    .map(DisponibilidadMenu::isAgotado).orElse(false))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "La variante está marcada como agotada");
        }
    }

    @Transactional(readOnly = true)
    public List<Equivalencia> equivalencias(JwtUser actor, Long idSucursal, Long idProducto) {
        return equivalenciaService.equivalencias(actor, idSucursal, idProducto);
    }

    @Transactional
    public Equivalencia crearEquivalencia(JwtUser actor, Long idSucursal, Long idProducto, EquivalenciaSolicitud request) {
        return equivalenciaService.crearEquivalencia(actor, idSucursal, idProducto, request);
    }

    @Transactional
    public void archivarEquivalencia(JwtUser actor, Long idSucursal, Long idProducto, Long idEquivalencia) {
        equivalenciaService.archivarEquivalencia(actor, idSucursal, idProducto, idEquivalencia);
    }

    @Transactional
    public ProveedorProducto asignarProveedor(JwtUser actor, Long idSucursal, Long idProducto, ProveedorProductoSolicitud request) {
        return proveedorService.asignarProveedor(actor, idSucursal, idProducto, request);
    }

    @Transactional(readOnly = true)
    public List<ProveedorProducto> proveedoresDeProducto(JwtUser actor, Long idSucursal, Long idProducto) {
        return proveedorService.proveedoresDeProducto(actor, idSucursal, idProducto);
    }

    @Transactional
    public void quitarProveedor(JwtUser actor, Long idSucursal, Long idProducto, Long idProveedor) {
        proveedorService.quitarProveedor(actor, idSucursal, idProducto, idProveedor);
    }

    boolean tieneAccesoGlobal(JwtUser actor) {
        return consultaCatalogoService.tieneAccesoGlobal(actor);
    }

    void autorizar(JwtUser actor, Long idSucursal, String permiso, boolean permiteAdminGlobal) {
        consultaCatalogoService.autorizar(actor, idSucursal, permiso, permiteAdminGlobal);
    }

    ProductoCatalogo productoVigente(Long branch, Long id) {
        return consultaCatalogoService.productoVigente(branch, id);
    }

    VarianteProducto variante(Long branch, Long idProducto, Long idVariante) {
        return consultaCatalogoService.variante(branch, idProducto, idVariante);
    }

    CategoriaMenu categoria(Long branch, Long id) {
        return categoriaService.categoria(branch, id);
    }

    Proveedor proveedor(Long branch, Long id) {
        return proveedorService.proveedor(branch, id);
    }

    UnidadMedida unidad(Long branch, Long id) {
        return unidadService.unidad(branch, id);
    }

    Producto productoDto(ProductoCatalogo p) {
        return consultaCatalogoService.productoDto(p);
    }

    Variante varianteDto(VarianteProducto v) {
        return consultaCatalogoService.varianteDto(v);
    }

    static void validarReglasDevolucion(boolean devolver, boolean reponer) {
        if (reponer && !devolver) solicitudInvalida("La reposición requiere que el producto admita devolución");
    }

    static String texto(String value, int max, String campo) {
        if (value == null || value.isBlank() || value.trim().length() > max) solicitudInvalida(campo + " inválido");
        return value.trim();
    }

    static String opcional(String value, int max) {
        if (value == null || value.isBlank()) return null;
        if (value.trim().length() > max) solicitudInvalida("Un texto supera el máximo permitido de " + max + " caracteres");
        return value.trim();
    }

    static void validarPaginacion(int page, int size) { if (page < 0 || size < 1 || size > 100) solicitudInvalida("Paginación inválida"); }

    static ResponseStatusException noEncontrado(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }

    static void solicitudInvalida(String message) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }

    static void conflicto(String message) { throw new ResponseStatusException(HttpStatus.CONFLICT, message); }
}
