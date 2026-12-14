package res.restaurante.restaurante.catalogo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.acceso.AccesoService;
import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.catalogo.entidad.*;
import res.restaurante.restaurante.catalogo.repositorio.*;
import res.restaurante.restaurante.config.security.JwtUser;

import static res.restaurante.restaurante.catalogo.CatalogoDto.*;

@Service
public class CatalogoService {
    private static final Set<String> TIPOS_PRODUCTO = Set.of("PLATO", "INSUMO", "PRODUCTO", "EXTRA", "COMBO");
    private static final String VARIANTE_UNICA = "Regular";
    private static final Set<String> TIPOS_UNIDAD = Set.of("UNIDAD", "MASA", "VOLUMEN", "OTRO");
    private static final Set<String> CANALES_PRECIO = Set.of("SALON", "DELIVERY");

    private final CategoriaMenuRepository categorias;
    private final ProveedorRepository proveedores;
    private final UnidadMedidaRepository unidades;
    private final ProductoCatalogoRepository productos;
    private final VarianteProductoRepository variantes;
    private final PrecioVarianteRepository precios;
    private final EquivalenciaProductoRepository equivalencias;
    private final ProductoProveedorRepository productoProveedores;
    private final DisponibilidadMenuRepository disponibilidades;
    private final ComponenteRecetaRepository componentesReceta;
    private final SucursalRepository sucursales;
    private final AccesoService acceso;

    public CatalogoService(CategoriaMenuRepository categorias, ProveedorRepository proveedores,
            UnidadMedidaRepository unidades, ProductoCatalogoRepository productos,
            VarianteProductoRepository variantes, PrecioVarianteRepository precios,
            EquivalenciaProductoRepository equivalencias, ProductoProveedorRepository productoProveedores,
            DisponibilidadMenuRepository disponibilidades, ComponenteRecetaRepository componentesReceta,
            SucursalRepository sucursales, AccesoService acceso) {
        this.categorias = categorias; this.proveedores = proveedores; this.unidades = unidades;
        this.productos = productos; this.variantes = variantes; this.precios = precios;
        this.equivalencias = equivalencias; this.productoProveedores = productoProveedores;
        this.disponibilidades = disponibilidades; this.componentesReceta = componentesReceta;
        this.sucursales = sucursales; this.acceso = acceso;
    }

    @Transactional(readOnly = true)
    public List<Categoria> categorias(JwtUser actor, Long idSucursal) {
        autorizar(actor, idSucursal, "menu.consultar", true);
        return categorias.findAllByIdSucursalAndActivaTrueOrderByNombreAsc(idSucursal).stream().map(this::dto).toList();
    }
    @Transactional
    public Categoria crearCategoria(JwtUser actor, Long idSucursal, CategoriaSolicitud request) {
        autorizar(actor, idSucursal, "menu.editar", true);
        String nombre = texto(request.nombre(), 100, "Nombre de categoría");
        if (categorias.existsByIdSucursalAndNombreIgnoreCaseAndActivaTrue(idSucursal, nombre)) conflicto("Ya existe una categoría con ese nombre en la sucursal");
        return dto(categorias.save(new CategoriaMenu(idSucursal, nombre, opcional(request.descripcion(), 240))));
    }
    @Transactional
    public Categoria editarCategoria(JwtUser actor, Long idSucursal, Long idCategoria, CategoriaSolicitud request) {
        autorizar(actor, idSucursal, "menu.editar", true);
        CategoriaMenu entity = categoria(idSucursal, idCategoria);
        String nombre = texto(request.nombre(), 100, "Nombre de categoría");
        if (!entity.getNombre().equalsIgnoreCase(nombre) && categorias.existsByIdSucursalAndNombreIgnoreCaseAndActivaTrue(idSucursal, nombre)) conflicto("Ya existe una categoría con ese nombre en la sucursal");
        entity.actualizar(nombre, opcional(request.descripcion(), 240));
        return dto(entity);
    }
    @Transactional
    public void archivarCategoria(JwtUser actor, Long idSucursal, Long idCategoria) {
        autorizar(actor, idSucursal, "menu.editar", true);
        categoria(idSucursal, idCategoria).archivar();
    }

    @Transactional(readOnly = true)
    public List<ProveedorVista> proveedores(JwtUser actor, Long idSucursal) {
        autorizar(actor, idSucursal, "catalogos.consultar", true);
        return proveedores.findAllByIdSucursalAndActivoTrueOrderByNombreAsc(idSucursal).stream().map(this::dto).toList();
    }
    @Transactional
    public ProveedorVista crearProveedor(JwtUser actor, Long idSucursal, ProveedorSolicitud request) {
        autorizar(actor, idSucursal, "proveedores.administrar", true);
        String nombre = texto(request.nombre(), 140, "Nombre de proveedor");
        if (proveedores.existsByIdSucursalAndNombreIgnoreCaseAndActivoTrue(idSucursal, nombre)) conflicto("Ya existe un proveedor con ese nombre en la sucursal");
        return dto(proveedores.save(new res.restaurante.restaurante.catalogo.entidad.Proveedor(idSucursal, nombre,
                opcional(request.contacto(), 160), opcional(request.telefono(), 40), opcional(request.notas(), 500))));
    }
    @Transactional
    public ProveedorVista editarProveedor(JwtUser actor, Long idSucursal, Long idProveedor, ProveedorSolicitud request) {
        autorizar(actor, idSucursal, "proveedores.administrar", true);
        var entity = proveedor(idSucursal, idProveedor);
        String nombre = texto(request.nombre(), 140, "Nombre de proveedor");
        if (!entity.getNombre().equalsIgnoreCase(nombre) && proveedores.existsByIdSucursalAndNombreIgnoreCaseAndActivoTrue(idSucursal, nombre)) conflicto("Ya existe un proveedor con ese nombre en la sucursal");
        entity.actualizar(nombre, opcional(request.contacto(), 160), opcional(request.telefono(), 40), opcional(request.notas(), 500));
        return dto(entity);
    }
    @Transactional
    public void archivarProveedor(JwtUser actor, Long idSucursal, Long idProveedor) {
        autorizar(actor, idSucursal, "proveedores.administrar", true);
        var entity = proveedor(idSucursal, idProveedor);
        if (productoProveedores.existsById_IdProveedorAndActivoTrue(idProveedor))
            conflicto("Quita primero las asociaciones activas de productos con este proveedor");
        entity.archivar();
    }

    @Transactional(readOnly = true)
    public List<Unidad> unidades(JwtUser actor, Long idSucursal) {
        autorizar(actor, idSucursal, "catalogos.consultar", true);
        return unidades.findAllByIdSucursalAndActivaTrueOrderByNombreAsc(idSucursal).stream().map(this::dto).toList();
    }
    @Transactional
    public Unidad crearUnidad(JwtUser actor, Long idSucursal, UnidadSolicitud request) {
        autorizar(actor, idSucursal, "unidades.administrar", true);
        String nombre = texto(request.nombre(), 80, "Nombre de unidad");
        String simbolo = texto(request.simbolo(), 16, "Símbolo de unidad");
        String tipo = request.tipo() == null ? "" : request.tipo().trim().toUpperCase();
        validarUnidad(tipo, request.escala());
        if (unidades.existsByIdSucursalAndNombreIgnoreCaseAndActivaTrue(idSucursal, nombre)
                || unidades.existsByIdSucursalAndSimboloIgnoreCaseAndActivaTrue(idSucursal, simbolo)) conflicto("Ya existe una unidad con ese nombre o símbolo en la sucursal");
        return dto(unidades.save(new UnidadMedida(idSucursal, nombre, simbolo, tipo, request.escala())));
    }
    @Transactional
    public Unidad editarUnidad(JwtUser actor, Long idSucursal, Long idUnidad, UnidadSolicitud request) {
        autorizar(actor, idSucursal, "unidades.administrar", true);
        UnidadMedida entity = unidad(idSucursal, idUnidad);
        String nombre = texto(request.nombre(), 80, "Nombre de unidad");
        String simbolo = texto(request.simbolo(), 16, "Símbolo de unidad");
        String tipo = request.tipo() == null ? "" : request.tipo().trim().toUpperCase();
        validarUnidad(tipo, request.escala());
        if ((!entity.getNombre().equalsIgnoreCase(nombre) && unidades.existsByIdSucursalAndNombreIgnoreCaseAndActivaTrue(idSucursal, nombre))
                || (!entity.getSimbolo().equalsIgnoreCase(simbolo) && unidades.existsByIdSucursalAndSimboloIgnoreCaseAndActivaTrue(idSucursal, simbolo))) conflicto("Ya existe una unidad con ese nombre o símbolo en la sucursal");
        if ((!entity.getTipo().equals(tipo) || entity.getEscala() != request.escala())
                && (productos.existsByIdUnidadBaseAndIdSucursalAndActivoTrueAndArchivadoFalse(idUnidad, idSucursal)
                || componentesReceta.existsByIdUnidadMedida(idUnidad))) conflicto("No se puede cambiar tipo o precisión de una unidad ya usada por productos o recetas");
        entity.actualizar(nombre, simbolo, tipo, request.escala());
        return dto(entity);
    }
    @Transactional
    public void archivarUnidad(JwtUser actor, Long idSucursal, Long idUnidad) {
        autorizar(actor, idSucursal, "unidades.administrar", true);
        UnidadMedida entity = unidad(idSucursal, idUnidad);
        if (productos.existsByIdUnidadBaseAndIdSucursalAndActivoTrueAndArchivadoFalse(idUnidad, idSucursal)
                || equivalencias.existsByIdUnidadPresentacionAndActivaTrue(idUnidad))
            conflicto("No se puede archivar una unidad en uso por productos o equivalencias activas");
        entity.archivar();
    }

    @Transactional(readOnly = true)
    public Page<Producto> productos(JwtUser actor, Long idSucursal, int pagina, int tamano) {
        autorizar(actor, idSucursal, "menu.consultar", true);
        validarPaginacion(pagina, tamano);
        return productos.findAllByIdSucursalAndArchivadoFalseOrderByNombreAsc(idSucursal, PageRequest.of(pagina, tamano))
                .map(this::productoDto);
    }
    @Transactional(readOnly = true)
    public Producto producto(JwtUser actor, Long idSucursal, Long idProducto) {
        autorizar(actor, idSucursal, "menu.consultar", true);
        return productoDto(productoVigente(idSucursal, idProducto));
    }
    @Transactional
    public Producto crearProducto(JwtUser actor, ProductoSolicitud request) {
        Long branch = request.idSucursal();
        autorizar(actor, branch, "menu.editar", true);
        String tipo = request.tipo() == null ? "" : request.tipo().trim().toUpperCase();
        if (!TIPOS_PRODUCTO.contains(tipo)) solicitudInvalida("Tipo de producto inválido");
        String nombre = texto(request.nombre(), 160, "Nombre de producto");
        if (productos.existsByIdSucursalAndTipoAndNombreIgnoreCaseAndArchivadoFalse(branch, tipo, nombre)) conflicto("Ya existe un producto de ese tipo con ese nombre en la sucursal");
        validarReglasDevolucion(request.permiteDevolucion(), request.permiteReposicion());
        if (request.idCategoriaMenu() != null) categoria(branch, request.idCategoriaMenu());
        if (request.idUnidadBase() != null) unidad(branch, request.idUnidadBase());
        if ("INSUMO".equals(tipo) && request.idUnidadBase() == null) solicitudInvalida("Un insumo requiere unidad base");
        var saved = productos.save(new ProductoCatalogo(branch, request.idCategoriaMenu(), request.idUnidadBase(), nombre,
                opcional(request.descripcion(), 600), tipo, request.permiteDevolucion(), request.permiteReposicion()));
        return productoDto(saved);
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
        Variante variante = crearVariante(actor, branch, producto.idProducto(), new VarianteSolicitud(VARIANTE_UNICA));
        cambiarPrecio(actor, branch, producto.idProducto(), variante.idVarianteProducto(), new PrecioSolicitud("SALON", precioSalon));
        if (precioDelivery != null) {
            cambiarPrecio(actor, branch, producto.idProducto(), variante.idVarianteProducto(), new PrecioSolicitud("DELIVERY", precioDelivery));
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
        autorizar(actor,branch,"menu.editar",true);
        return productoDto(productoVigente(branch,existing));
    }
    public Long buscarVarianteImportacion(Long product,String name) {
        return variantes.findAllByIdProductoOrderByNombreAsc(product).stream()
                .filter(v->normalizarNombre(v.getNombre()).equals(normalizarNombre(name)))
                .map(VarianteProducto::getIdVarianteProducto).findFirst().orElse(null);
    }
    public Variante importarVariante(JwtUser actor,Long branch,Long product,String name) {
        Long id=buscarVarianteImportacion(product,name);
        return id==null?crearVariante(actor,branch,product,new VarianteSolicitud(name)):varianteDto(variantes.findById(id).orElseThrow());
    }
    public Precio importarPrecio(JwtUser actor,Long branch,Long product,Long variant,String channel,BigDecimal amount) {
        return cambiarPrecio(actor,branch,product,variant,new PrecioSolicitud(channel,amount));
    }
    private static String normalizarNombre(String value){return value.trim().toLowerCase(java.util.Locale.ROOT);}
    @Transactional
    public Producto editarProducto(JwtUser actor, Long idSucursal, Long idProducto, ProductoEdicion request) {
        autorizar(actor, idSucursal, "menu.editar", true);
        ProductoCatalogo entity = productoVigente(idSucursal, idProducto);
        validarReglasDevolucion(request.permiteDevolucion(), request.permiteReposicion());
        if (request.idCategoriaMenu() != null) categoria(idSucursal, request.idCategoriaMenu());
        if (request.idUnidadBase() != null) unidad(idSucursal, request.idUnidadBase());
        if ("INSUMO".equals(entity.getTipo()) && request.idUnidadBase() == null) solicitudInvalida("Un insumo requiere unidad base");
        if (!java.util.Objects.equals(entity.getIdUnidadBase(), request.idUnidadBase())
                && (componentesReceta.existsByIdProductoInsumo(idProducto) || equivalencias.existsByIdProductoAndActivaTrue(idProducto)))
            conflicto("La unidad base ya está referenciada por recetas o equivalencias; conserve su historial");
        String nombre = texto(request.nombre(), 160, "Nombre de producto");
        if (!entity.getNombre().equalsIgnoreCase(nombre) && productos.existsByIdSucursalAndTipoAndNombreIgnoreCaseAndArchivadoFalse(idSucursal, entity.getTipo(), nombre)) conflicto("Ya existe un producto de ese tipo con ese nombre en la sucursal");
        entity.actualizar(request.idCategoriaMenu(), request.idUnidadBase(), nombre, opcional(request.descripcion(), 600),
                request.permiteDevolucion(), request.permiteReposicion());
        return productoDto(entity);
    }
    @Transactional
    public void cambiarEstadoProducto(JwtUser actor, Long idSucursal, Long idProducto, boolean activo) {
        autorizar(actor, idSucursal, "menu.editar", true);
        productoVigente(idSucursal, idProducto).cambiarActivo(activo);
    }
    @Transactional
    public void archivarProducto(JwtUser actor, Long idSucursal, Long idProducto) {
        autorizar(actor, idSucursal, "menu.editar", true);
        productoVigente(idSucursal, idProducto).archivar();
    }

    @Transactional
    public Variante crearVariante(JwtUser actor, Long idSucursal, Long idProducto, VarianteSolicitud request) {
        autorizar(actor, idSucursal, "menu.editar", true);
        ProductoCatalogo producto = productoVigente(idSucursal, idProducto);
        if ("INSUMO".equals(producto.getTipo())) solicitudInvalida("Los insumos no se venden como variantes de menú");
        String nombre = texto(request.nombre(), 100, "Nombre de variante");
        if (variantes.existsByIdProductoAndNombreIgnoreCase(idProducto, nombre)) conflicto("Ya existe una variante con ese nombre");
        return varianteDto(variantes.save(new VarianteProducto(idProducto, nombre)));
    }
    @Transactional
    public Variante editarVariante(JwtUser actor, Long idSucursal, Long idProducto, Long idVariante, VarianteSolicitud request) {
        autorizar(actor, idSucursal, "menu.editar", true);
        var entity = variante(idSucursal, idProducto, idVariante);
        String nombre = texto(request.nombre(), 100, "Nombre de variante");
        if (!entity.getNombre().equalsIgnoreCase(nombre) && variantes.existsByIdProductoAndNombreIgnoreCase(idProducto, nombre)) conflicto("Ya existe una variante con ese nombre");
        entity.actualizar(nombre);
        return varianteDto(entity);
    }
    @Transactional
    public void archivarVariante(JwtUser actor, Long idSucursal, Long idProducto, Long idVariante) {
        autorizar(actor, idSucursal, "menu.editar", true);
        variante(idSucursal, idProducto, idVariante).archivar();
    }

    @Transactional
    public Precio cambiarPrecio(JwtUser actor, Long idSucursal, Long idProducto, Long idVariante, PrecioSolicitud request) {
        autorizar(actor, idSucursal, "menu.precios.editar", true);
        VarianteProducto variante = variante(idSucursal, idProducto, idVariante);
        String canal = request.canal() == null ? "" : request.canal().trim().toUpperCase();
        BigDecimal importe = request.importe();
        if (!CANALES_PRECIO.contains(canal) || importe == null || importe.signum() < 0 || importe.scale() > 2 || importe.precision() > 12)
            solicitudInvalida("Canal o importe de precio inválido");
        precios.bloquearCambiosPrecios();
        var vigente = precios.buscarVigenteParaActualizar(idVariante, canal);
        if (vigente.isPresent() && vigente.get().getImporte().compareTo(importe) == 0) return dto(vigente.get());
        Instant ahora = Instant.now();
        vigente.ifPresent(value -> value.cerrar(ahora));
        if (vigente.isPresent()) precios.flush();
        return dto(precios.save(new PrecioVariante(variante.getIdVarianteProducto(), canal, importe)));
    }
    @Transactional(readOnly = true)
    public List<Precio> historialPrecios(JwtUser actor, Long idSucursal, Long idProducto, Long idVariante) {
        autorizar(actor, idSucursal, "menu.precios.editar", true);
        variante(idSucursal, idProducto, idVariante);
        return precios.findAllByIdVarianteProductoOrderByVigenteDesdeDesc(idVariante).stream().map(this::dto).toList();
    }

    @Transactional
    public void cambiarAgotadoProducto(JwtUser actor, Long idSucursal, Long idProducto, DisponibilidadSolicitud request) {
        autorizar(actor, idSucursal, "menu.agotados.editar", false);
        ProductoCatalogo producto = productoVigente(idSucursal, idProducto);
        disponibilidades.bloquearCambiosDisponibilidad();
        DisponibilidadMenu d = disponibilidades.findByIdProducto(idProducto).orElseGet(() ->
                disponibilidades.save(new DisponibilidadMenu(idProducto, null, request.agotado(), opcional(request.motivo(), 240))));
        if (d.getIdDisponibilidadMenu() != null) d.actualizar(request.agotado(), opcional(request.motivo(), 240));
    }
    @Transactional
    public void cambiarAgotadoVariante(JwtUser actor, Long idSucursal, Long idProducto, Long idVariante, DisponibilidadSolicitud request) {
        autorizar(actor, idSucursal, "menu.agotados.editar", false);
        VarianteProducto variante = variante(idSucursal, idProducto, idVariante);
        disponibilidades.bloquearCambiosDisponibilidad();
        DisponibilidadMenu d = disponibilidades.findByIdVarianteProducto(idVariante).orElseGet(() ->
                disponibilidades.save(new DisponibilidadMenu(null, variante.getIdVarianteProducto(), request.agotado(), opcional(request.motivo(), 240))));
        if (d.getIdDisponibilidadMenu() != null) d.actualizar(request.agotado(), opcional(request.motivo(), 240));
    }

    /** Regla común que el flujo de ventas debe ejecutar antes de confirmar una línea del menú. */
    @Transactional(readOnly = true)
    public void validarDisponibleParaVenta(Long idSucursal, Long idProducto, Long idVariante) {
        ProductoCatalogo producto = productoVigente(idSucursal, idProducto);
        if (!producto.isActivo()) throw new ResponseStatusException(HttpStatus.CONFLICT, "El producto está inactivo");
        if (disponibilidades.findByIdProducto(idProducto).map(DisponibilidadMenu::isAgotado).orElse(false))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El producto está marcado como agotado");
        if (idVariante != null) {
            VarianteProducto seleccionada = variante(idSucursal, idProducto, idVariante);
            if (disponibilidades.findByIdVarianteProducto(seleccionada.getIdVarianteProducto())
                    .map(DisponibilidadMenu::isAgotado).orElse(false))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "La variante está marcada como agotada");
        }
    }

    @Transactional(readOnly = true)
    public List<Equivalencia> equivalencias(JwtUser actor, Long idSucursal, Long idProducto) {
        autorizar(actor, idSucursal, "unidades.administrar", true);
        ProductoCatalogo producto = productoVigente(idSucursal, idProducto);
        List<Equivalencia> out = new java.util.ArrayList<>();
        for (EquivalenciaProducto e : equivalencias.findAllByIdProductoAndActivaTrueOrderByIdEquivalenciaProductoAsc(idProducto)) {
            UnidadMedida unidad = unidad(idSucursal, e.getIdUnidadPresentacion());
            out.add(new Equivalencia(e.getIdEquivalenciaProducto(), producto.getIdProducto(), unidad.getIdUnidadMedida(),
                    unidad.getNombre(), unidad.getSimbolo(), e.getFactorBase(), e.getDescripcion()));
        }
        return List.copyOf(out);
    }
    @Transactional
    public Equivalencia crearEquivalencia(JwtUser actor, Long idSucursal, Long idProducto, EquivalenciaSolicitud request) {
        autorizar(actor, idSucursal, "unidades.administrar", true);
        ProductoCatalogo producto = productoVigente(idSucursal, idProducto);
        if (producto.getIdUnidadBase() == null) solicitudInvalida("El producto no tiene unidad base configurada");
        UnidadMedida base = unidad(idSucursal, producto.getIdUnidadBase());
        UnidadMedida presentacion = unidad(idSucursal, request.idUnidadPresentacion());
        if (base.getIdUnidadMedida().equals(presentacion.getIdUnidadMedida())) solicitudInvalida("La equivalencia de la unidad base ya es uno y no se registra");
        if (!base.getTipo().equals(presentacion.getTipo())) solicitudInvalida("La unidad de presentación debe ser compatible con la unidad base");
        if (request.factorBase() == null || request.factorBase().signum() <= 0 || request.factorBase().scale() > 6 || request.factorBase().precision() > 18)
            solicitudInvalida("El factor de conversión debe ser positivo y tener hasta seis decimales");
        if (equivalencias.findAllByIdProductoAndActivaTrueOrderByIdEquivalenciaProductoAsc(idProducto).stream()
                .anyMatch(e -> e.getIdUnidadPresentacion().equals(request.idUnidadPresentacion()))) conflicto("Ya existe una equivalencia activa para esa presentación");
        EquivalenciaProducto e = equivalencias.save(new EquivalenciaProducto(idProducto, request.idUnidadPresentacion(),
                request.factorBase(), opcional(request.descripcion(), 160)));
        return new Equivalencia(e.getIdEquivalenciaProducto(), idProducto, presentacion.getIdUnidadMedida(),
                presentacion.getNombre(), presentacion.getSimbolo(), e.getFactorBase(), e.getDescripcion());
    }
    @Transactional
    public void archivarEquivalencia(JwtUser actor, Long idSucursal, Long idProducto, Long idEquivalencia) {
        autorizar(actor, idSucursal, "unidades.administrar", true);
        productoVigente(idSucursal, idProducto);
        equivalencias.findByIdEquivalenciaProductoAndIdProducto(idEquivalencia, idProducto)
                .orElseThrow(() -> noEncontrado("Equivalencia inexistente")).archivar();
    }

    @Transactional
    public ProveedorProducto asignarProveedor(JwtUser actor, Long idSucursal, Long idProducto, ProveedorProductoSolicitud request) {
        autorizar(actor, idSucursal, "proveedores.administrar", true);
        productoVigente(idSucursal, idProducto);
        Proveedor proveedor = proveedor(idSucursal, request.idProveedor());
        var entity = productoProveedores.findById_IdProductoAndId_IdProveedor(idProducto, proveedor.getIdProveedor()).orElse(null);
        if (entity != null && entity.isActivo()) conflicto("El proveedor ya está asignado al producto");
        if (entity != null) entity.actualizar(opcional(request.referencia(), 100));
        else entity = productoProveedores.save(new ProductoProveedor(idProducto, proveedor.getIdProveedor(), opcional(request.referencia(), 100)));
        return new ProveedorProducto(proveedor.getIdProveedor(), proveedor.getNombre(), entity.getReferencia());
    }
    @Transactional(readOnly = true)
    public List<ProveedorProducto> proveedoresDeProducto(JwtUser actor, Long idSucursal, Long idProducto) {
        autorizar(actor, idSucursal, "catalogos.consultar", true);
        productoVigente(idSucursal, idProducto);
        return productoProveedores.findAllById_IdProductoAndActivoTrueOrderById_IdProveedorAsc(idProducto).stream()
                .map(link -> proveedor(idSucursal, link.getId().getIdProveedor()))
                .map(p -> new ProveedorProducto(p.getIdProveedor(), p.getNombre(), productoProveedores
                        .findById_IdProductoAndId_IdProveedor(idProducto, p.getIdProveedor()).orElseThrow().getReferencia())).toList();
    }
    @Transactional
    public void quitarProveedor(JwtUser actor, Long idSucursal, Long idProducto, Long idProveedor) {
        autorizar(actor, idSucursal, "proveedores.administrar", true);
        productoVigente(idSucursal, idProducto);
        productoProveedores.findById_IdProductoAndId_IdProveedor(idProducto, idProveedor)
                .orElseThrow(() -> noEncontrado("Proveedor no asignado al producto")).archivar();
    }

    boolean tieneAccesoGlobal(JwtUser actor) {
        return acceso.permisos(actor.userId(), actor.branchId()).contains("roles.administrar");
    }
    void autorizar(JwtUser actor, Long idSucursal, String permiso, boolean permiteAdminGlobal) {
        if (idSucursal == null || idSucursal <= 0) solicitudInvalida("Sucursal inválida");
        sucursales.findByIdSucursalAndActivaTrue(idSucursal).orElseThrow(() -> noEncontrado("Sucursal inexistente o inactiva"));
        if (permiteAdminGlobal && tieneAccesoGlobal(actor)) return;
        if (!acceso.permisos(actor.userId(), idSucursal).contains(permiso))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Permiso insuficiente para la sucursal indicada");
    }

    ProductoCatalogo productoVigente(Long branch, Long id) {
        ProductoCatalogo p = productos.findByIdProductoAndIdSucursal(id, branch).orElseThrow(() -> noEncontrado("Producto inexistente"));
        if (p.isArchivado()) throw noEncontrado("Producto archivado");
        return p;
    }
    VarianteProducto variante(Long branch, Long idProducto, Long idVariante) {
        productoVigente(branch, idProducto);
        VarianteProducto v = variantes.findByIdVarianteProductoAndIdProducto(idVariante, idProducto).orElseThrow(() -> noEncontrado("Variante inexistente"));
        if (!v.isActiva()) throw noEncontrado("Variante archivada");
        return v;
    }
    CategoriaMenu categoria(Long branch, Long id) {
        CategoriaMenu c = categorias.findByIdCategoriaMenuAndIdSucursal(id, branch).orElseThrow(() -> noEncontrado("Categoría inexistente"));
        if (!c.isActiva()) throw noEncontrado("Categoría archivada"); return c;
    }
    Proveedor proveedor(Long branch, Long id) {
        Proveedor p = proveedores.findByIdProveedorAndIdSucursal(id, branch).orElseThrow(() -> noEncontrado("Proveedor inexistente"));
        if (!p.isActivo()) throw noEncontrado("Proveedor archivado"); return p;
    }
    UnidadMedida unidad(Long branch, Long id) {
        UnidadMedida u = unidades.findByIdUnidadMedidaAndIdSucursal(id, branch).orElseThrow(() -> noEncontrado("Unidad inexistente"));
        if (!u.isActiva()) throw noEncontrado("Unidad archivada"); return u;
    }
    Producto productoDto(ProductoCatalogo p) {
        List<Variante> vs = variantes.findAllByIdProductoAndActivaTrueOrderByIdVarianteProductoAsc(p.getIdProducto()).stream().map(this::varianteDto).toList();
        boolean agotado = disponibilidades.findByIdProducto(p.getIdProducto()).map(DisponibilidadMenu::isAgotado).orElse(false);
        return new Producto(p.getIdProducto(), p.getIdSucursal(), p.getIdCategoriaMenu(), p.getIdUnidadBase(), p.getNombre(),
                p.getDescripcion(), p.getTipo(), p.isPermiteDevolucion(), p.isPermiteReposicion(), p.isActivo(), p.isArchivado(), agotado, vs);
    }
    Variante varianteDto(VarianteProducto v) {
        BigDecimal salon = precioVigente(v.getIdVarianteProducto(), "SALON").map(PrecioVariante::getImporte).orElse(null);
        BigDecimal delivery = precioVigente(v.getIdVarianteProducto(), "DELIVERY").map(PrecioVariante::getImporte).orElse(null);
        boolean agotado = disponibilidades.findByIdVarianteProducto(v.getIdVarianteProducto()).map(DisponibilidadMenu::isAgotado).orElse(false);
        return new Variante(v.getIdVarianteProducto(), v.getIdProducto(), v.getNombre(), v.isActiva(), salon, delivery, agotado);
    }
    private java.util.Optional<PrecioVariante> precioVigente(Long variante, String canal) {
        return precios.findFirstByIdVarianteProductoAndCanalAndVigenteHastaIsNull(variante, canal);
    }
    private Categoria dto(CategoriaMenu c) { return new Categoria(c.getIdCategoriaMenu(), c.getIdSucursal(), c.getNombre(), c.getDescripcion(), c.isActiva()); }
    private ProveedorVista dto(res.restaurante.restaurante.catalogo.entidad.Proveedor p) { return new ProveedorVista(p.getIdProveedor(), p.getIdSucursal(), p.getNombre(), p.getContacto(), p.getTelefono(), p.getNotas(), p.isActivo()); }
    private Unidad dto(UnidadMedida u) { return new Unidad(u.getIdUnidadMedida(), u.getIdSucursal(), u.getNombre(), u.getSimbolo(), u.getTipo(), u.getEscala(), u.isActiva()); }
    private Precio dto(PrecioVariante p) { return new Precio(p.getIdPrecioVariante(), p.getCanal(), p.getImporte(), p.getVigenteDesde(), p.getVigenteHasta()); }
    private static void validarUnidad(String tipo, int escala) {
        if (!TIPOS_UNIDAD.contains(tipo) || escala < 0 || escala > 6) solicitudInvalida("Tipo o precisión de unidad inválidos");
    }
    private static void validarReglasDevolucion(boolean devolver, boolean reponer) {
        if (reponer && !devolver) solicitudInvalida("La reposición requiere que el producto admita devolución");
    }
    private static String texto(String value, int max, String campo) {
        if (value == null || value.isBlank() || value.trim().length() > max) solicitudInvalida(campo + " inválido");
        return value.trim();
    }
    private static String opcional(String value, int max) {
        if (value == null || value.isBlank()) return null;
        if (value.trim().length() > max) solicitudInvalida("Un texto supera el máximo permitido de " + max + " caracteres");
        return value.trim();
    }
    private static void validarPaginacion(int page, int size) { if (page < 0 || size < 1 || size > 100) solicitudInvalida("Paginación inválida"); }
    static ResponseStatusException noEncontrado(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }
    static void solicitudInvalida(String message) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    static void conflicto(String message) { throw new ResponseStatusException(HttpStatus.CONFLICT, message); }
}
