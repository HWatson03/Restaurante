package res.restaurante.restaurante.catalogo;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import res.restaurante.restaurante.catalogo.entidad.ComponenteReceta;
import res.restaurante.restaurante.catalogo.entidad.ProductoCatalogo;
import res.restaurante.restaurante.catalogo.entidad.RecetaVersion;
import res.restaurante.restaurante.catalogo.entidad.UnidadMedida;
import res.restaurante.restaurante.catalogo.repositorio.ComponenteRecetaRepository;
import res.restaurante.restaurante.catalogo.repositorio.ProductoCatalogoRepository;
import res.restaurante.restaurante.catalogo.repositorio.RecetaVersionRepository;
import res.restaurante.restaurante.catalogo.repositorio.UnidadMedidaRepository;
import res.restaurante.restaurante.config.security.JwtUser;

import static res.restaurante.restaurante.catalogo.CatalogoDto.*;

@Service
public class RecetaService {
    private final CatalogoService catalogo;
    private final RecetaVersionRepository recetas;
    private final ComponenteRecetaRepository componentes;
    private final ProductoCatalogoRepository productos;
    private final UnidadMedidaRepository unidades;

    public RecetaService(CatalogoService catalogo, RecetaVersionRepository recetas,
            ComponenteRecetaRepository componentes, ProductoCatalogoRepository productos,
            UnidadMedidaRepository unidades) {
        this.catalogo = catalogo; this.recetas = recetas;
        this.componentes = componentes; this.productos = productos; this.unidades = unidades;
    }

    @Transactional(readOnly = true)
    public List<Receta> historial(JwtUser actor, Long idSucursal, Long idProducto, Long idVariante) {
        catalogo.autorizar(actor, idSucursal, "recetas.consultar", true);
        ProductoCatalogo producto = catalogo.productoVigente(idSucursal, idProducto);
        validarObjetivo(producto, idSucursal, idVariante);
        return recetas.findAllByIdProductoAndIdVarianteProductoOrderByNumeroVersionDesc(idProducto, idVariante)
                .stream().map(this::dto).toList();
    }

    @Transactional
    public Receta crearVersion(JwtUser actor, Long idSucursal, Long idProducto, RecetaSolicitud request) {
        ProductoCatalogo producto = catalogo.productoVigente(idSucursal, idProducto);
        validarObjetivo(producto, idSucursal, request.idVarianteProducto());
        String permiso = recetas.obtenerUltimaVersion(idProducto, request.idVarianteProducto()) == 0
                ? "recetas.crear" : "recetas.editar";
        catalogo.autorizar(actor, idSucursal, permiso, true);
        if (request.componentes() == null || request.componentes().isEmpty() || request.componentes().size() > 100)
            CatalogoService.solicitudInvalida("La receta debe tener entre 1 y 100 componentes");
        HashSet<Long> insumos = new HashSet<>();
        for (ComponenteSolicitud c : request.componentes()) {
            if (c == null || c.idProductoInsumo() == null || c.cantidad() == null || c.cantidad().signum() <= 0
                    || c.cantidad().scale() > 6 || c.cantidad().precision() > 18)
                CatalogoService.solicitudInvalida("Cada componente requiere insumo y cantidad positiva con hasta seis decimales");
            if (!insumos.add(c.idProductoInsumo())) CatalogoService.solicitudInvalida("No repitas el mismo insumo; suma sus cantidades en un solo componente");
            ProductoCatalogo insumo = productos.findById(c.idProductoInsumo()).orElseThrow(() -> CatalogoService.noEncontrado("Insumo inexistente"));
            if (!insumo.getIdSucursal().equals(idSucursal) || insumo.isArchivado() || !insumo.isActivo())
                CatalogoService.noEncontrado("Insumo inexistente o inactivo en esta sucursal");
            if (!"INSUMO".equals(insumo.getTipo()) || insumo.getIdUnidadBase() == null)
                CatalogoService.solicitudInvalida("Los componentes deben ser insumos con unidad base definida");
            catalogo.unidad(idSucursal, insumo.getIdUnidadBase());
        }
        String instructions = request.instrucciones() == null || request.instrucciones().isBlank()
                ? null : request.instrucciones().trim();
        if (instructions != null && instructions.length() > 2000) CatalogoService.solicitudInvalida("Las instrucciones superan 2000 caracteres");
        recetas.bloquearCreacionVersiones();
        int nextVersion = recetas.obtenerUltimaVersion(idProducto, request.idVarianteProducto()) + 1;
        RecetaVersion version = recetas.saveAndFlush(new RecetaVersion(idProducto, request.idVarianteProducto(), nextVersion,
                instructions));
        int order = 0;
        for (ComponenteSolicitud c : request.componentes()) {
            ProductoCatalogo insumo = productos.findById(c.idProductoInsumo()).orElseThrow();
            componentes.save(new ComponenteReceta(version.getIdRecetaVersion(), insumo.getIdProducto(),
                    insumo.getIdUnidadBase(), c.cantidad(), order++));
        }
        return dto(version);
    }

    private void validarObjetivo(ProductoCatalogo producto, Long idSucursal, Long idVariante) {
        if ("INSUMO".equals(producto.getTipo())) CatalogoService.solicitudInvalida("Un insumo no admite receta de preparación");
        if (idVariante != null) catalogo.variante(idSucursal, producto.getIdProducto(), idVariante);
    }

    private Receta dto(RecetaVersion r) {
        List<Componente> contenido = componentes.findAllByIdRecetaVersionOrderByOrdenAsc(r.getIdRecetaVersion()).stream()
                .map(c -> {
                    ProductoCatalogo producto = productos.findById(c.getIdProductoInsumo()).orElseThrow();
                    UnidadMedida unidad = unidades.findById(c.getIdUnidadMedida()).orElseThrow();
                    return new Componente(c.getIdProductoInsumo(), producto.getNombre(), c.getIdUnidadMedida(),
                            unidad.getNombre(), c.getCantidad(), c.getOrden());
                }).toList();
        return new Receta(r.getIdRecetaVersion(), r.getIdProducto(), r.getIdVarianteProducto(), r.getNumeroVersion(),
                r.getInstrucciones(), r.getFechaCreacion(), contenido);
    }
}
