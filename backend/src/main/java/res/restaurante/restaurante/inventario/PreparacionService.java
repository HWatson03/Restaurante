package res.restaurante.restaurante.inventario;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import res.restaurante.restaurante.catalogo.entidad.ProductoCatalogo;
import res.restaurante.restaurante.catalogo.repositorio.ComponenteRecetaRepository;
import res.restaurante.restaurante.catalogo.repositorio.ProductoCatalogoRepository;
import res.restaurante.restaurante.catalogo.repositorio.RecetaVersionRepository;
import res.restaurante.restaurante.config.security.JwtUser;
import res.restaurante.restaurante.inventario.entidad.*;
import res.restaurante.restaurante.inventario.repositorio.*;

import static res.restaurante.restaurante.inventario.InventarioDto.*;

@Service
@RequiredArgsConstructor
class PreparacionService {
    private final ProductoCatalogoRepository productos;
    private final LoteInventarioRepository lotes;
    private final MovimientoInventarioRepository movimientos;
    private final RecetaVersionRepository recetas;
    private final ComponenteRecetaRepository componentes;
    private final ExistenciaService existenciaService;

    List<Movimiento> consumirReceta(JwtUser actor,Long branch,Long product,Long versionId,
            BigDecimal porciones,String referencia,String key) {
        existenciaService.autorizar(actor,branch,"ventas.cobrar");
        if(porciones==null||porciones.signum()<=0||porciones.scale()>6) ExistenciaService.invalido("Las porciones deben ser positivas y tener hasta seis decimales");
        String idempotency=existenciaService.clave(key);
        ProductoCatalogo menu=productos.findByIdProductoAndIdSucursal(product,branch).filter(p->p.isActivo()&&!p.isArchivado())
                .orElseThrow(()->ExistenciaService.noEncontrado("Producto de receta inexistente en esta sucursal"));
        if("INSUMO".equals(menu.getTipo())) ExistenciaService.invalido("La preparación requiere un producto de menú");
        var receta=recetas.findByIdRecetaVersionAndIdProducto(versionId,product).orElseThrow(()->ExistenciaService.noEncontrado("Versión de receta inexistente"));
        List<MovimientoInventario> replay=movimientos.findAllByIdSucursalAndClaveIdempotenciaOrderByIdMovimientoInventario(branch,idempotency);
        if(!replay.isEmpty()) {
            String reason="Preparación receta v"+receta.getNumeroVersion(); String ref=existenciaService.texto(referencia,160,"Referencia");
            java.util.Map<Long,BigDecimal> expected=new java.util.HashMap<>();
            for(var c:componentes.findAllByIdRecetaVersionOrderByOrdenAsc(receta.getIdRecetaVersion()))
                expected.merge(c.getIdProductoInsumo(),c.getCantidad().multiply(porciones).stripTrailingZeros(),BigDecimal::add);
            java.util.Map<Long,BigDecimal> actual=new java.util.HashMap<>();
            for(MovimientoInventario m:replay) {
                if(!m.getTipo().equals("PREPARACION")||!java.util.Objects.equals(m.getReferencia(),ref)||!java.util.Objects.equals(m.getMotivo(),reason))
                    ExistenciaService.conflicto("La Idempotency-Key ya se usó con otro contenido");
                actual.merge(m.getIdProducto(),m.getCantidad(),BigDecimal::add);
            }
            if(actual.size()!=expected.size()||expected.entrySet().stream().anyMatch(e->actual.get(e.getKey())==null||actual.get(e.getKey()).compareTo(e.getValue())!=0))
                ExistenciaService.conflicto("La Idempotency-Key ya se usó con otro contenido");
            return replay.stream().map(existenciaService::dto).toList();
        }
        List<Movimiento> result=new ArrayList<>();
        for(var c:componentes.findAllByIdRecetaVersionOrderByOrdenAsc(receta.getIdRecetaVersion()).stream()
                .sorted(java.util.Comparator.comparing(res.restaurante.restaurante.catalogo.entidad.ComponenteReceta::getIdProductoInsumo)).toList()) {
            existenciaService.insumo(branch,c.getIdProductoInsumo());
            BigDecimal cantidad=c.getCantidad().multiply(porciones).stripTrailingZeros();
            OperacionSolicitud req=new OperacionSolicitud(cantidad,existenciaService.texto(referencia,160,"Referencia"),"Preparación receta v"+receta.getNumeroVersion(),idempotency);
            result.addAll(existenciaService.consumir(actor,branch,c.getIdProductoInsumo(),req,"PREPARACION"));
        }
        return List.copyOf(result);
    }

    List<Movimiento> prepararPiezas(JwtUser actor, Long branch, Long product, OperacionSolicitud request) {
        existenciaService.autorizar(actor,branch,"cocina.preparar");
        return existenciaService.consumir(actor,branch,product,request,"PREPARACION");
    }

    String validarArticuloRecepcion(Long sucursal, Long producto, BigDecimal recibida,
            BigDecimal observada, boolean despiece) {
        ProductoCatalogo articulo = existenciaService.insumo(sucursal, producto);
        existenciaService.validarCantidad(articulo, recibida);
        existenciaService.validarCantidadNoNegativa(articulo, observada);
        if (despiece && (!"INSUMO".equals(articulo.getTipo())
                || !"UNIDAD".equals(existenciaService.unidad(articulo.getIdUnidadBase()).getTipo())
                || recibida.stripTrailingZeros().scale() > 0 || observada.stripTrailingZeros().scale() > 0)) {
            ExistenciaService.invalido("Para despiezar, cuenta los insumos por unidad");
        }
        return articulo.getNombre();
    }

    void bloquearArticulosRecepcion(Long sucursal, List<Long> articulos) {
        articulos.stream().distinct().sorted().forEach(id -> lotes.bloquearArticulo(sucursal, id));
    }

    void prepararDesdeRecepcion(Long sucursal, Long producto, Long idLote, OperacionSolicitud solicitud) {
        ProductoCatalogo articulo = existenciaService.insumo(sucursal, producto);
        existenciaService.validarCantidad(articulo, solicitud.cantidad());
        existenciaService.asegurarSinConteo(sucursal, producto);
        existenciaService.vencerReservas(sucursal, producto);
        LoteInventario lote = lotes.lotesDisponiblesParaActualizar(sucursal, producto, existenciaService.hoy()).stream()
                .filter(l -> l.getIdLoteInventario().equals(idLote))
                .findFirst().orElseThrow(() -> ExistenciaService.noEncontrado("Esta recepción ya no tiene stock vigente"));
        if (lote.getCantidadRestante().compareTo(solicitud.cantidad()) < 0
                || existenciaService.saldoInterno(sucursal, producto).disponible().compareTo(solicitud.cantidad()) < 0) {
            ExistenciaService.conflicto("La recepción no tiene suficiente stock disponible para el despiece");
        }
        lote.consumir(solicitud.cantidad());
        movimientos.save(new MovimientoInventario(sucursal, producto, idLote, "PREPARACION",
                solicitud.cantidad(), solicitud.referencia(), solicitud.motivo(), solicitud.claveIdempotencia(), null));
    }
}
