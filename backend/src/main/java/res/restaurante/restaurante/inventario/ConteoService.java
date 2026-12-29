package res.restaurante.restaurante.inventario;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import res.restaurante.restaurante.catalogo.entidad.ProductoCatalogo;
import res.restaurante.restaurante.config.security.JwtUser;
import res.restaurante.restaurante.inventario.entidad.*;
import res.restaurante.restaurante.inventario.repositorio.*;

import static res.restaurante.restaurante.inventario.InventarioDto.*;

@Service
@RequiredArgsConstructor
class ConteoService {
    private final LoteInventarioRepository lotes;
    private final MovimientoInventarioRepository movimientos;
    private final ConteoInventarioRepository conteos;
    private final DetalleConteoInventarioRepository detalles;
    private final ExistenciaService existenciaService;

    Conteo iniciarConteo(JwtUser actor,Long branch,ConteoSolicitud request) {
        existenciaService.autorizar(actor,branch,"inventario.conteos");
        if(request.idProductos()==null||request.idProductos().isEmpty()||request.idProductos().size()>1000) ExistenciaService.invalido("El conteo debe incluir entre 1 y 1000 artículos");
        if(new HashSet<>(request.idProductos()).size()!=request.idProductos().size()) ExistenciaService.invalido("No repitas artículos en el conteo");
        String reason=existenciaService.texto(request.motivo(),240,"Motivo");
        String key=existenciaService.clave(request.claveIdempotencia()); conteos.bloquearIdempotencia(branch,key);
        var prior=conteos.findByIdSucursalAndClaveIdempotencia(branch,key);
        if(prior.isPresent()) {
            List<Long> original=detalles.findAllByIdConteoInventarioOrderByIdProducto(prior.get().getIdConteoInventario()).stream().map(DetalleConteoInventario::getIdProducto).toList();
            if(!prior.get().getMotivo().equals(reason)||!original.equals(request.idProductos().stream().sorted().toList()))
                ExistenciaService.conflicto("La Idempotency-Key ya se usó con otro contenido");
            return dto(prior.get());
        }
        for(Long id:request.idProductos().stream().sorted().toList()) { existenciaService.insumo(branch,id); lotes.bloquearArticulo(branch,id); existenciaService.asegurarSinConteo(branch,id); existenciaService.vencerReservas(branch,id); }
        ConteoInventario count=conteos.saveAndFlush(new ConteoInventario(branch,reason,key));
        for(Long id:request.idProductos()) detalles.save(new DetalleConteoInventario(count.getIdConteoInventario(),id,existenciaService.nz(lotes.saldoFisico(branch,id))));
        return dto(count);
    }

    Conteo ingresarConteo(JwtUser actor,Long branch,Long countId,Long product,BigDecimal counted) {
        existenciaService.autorizar(actor,branch,"inventario.conteos"); ConteoInventario c=conteoAbierto(branch,countId);
        if(counted==null||counted.signum()<0||counted.scale()>6) ExistenciaService.invalido("La cantidad contada debe ser cero o mayor y tener hasta seis decimales");
        ProductoCatalogo p=existenciaService.insumo(branch,product); existenciaService.validarCantidadNoNegativa(p,counted);
        DetalleConteoInventario d=detalles.findByIdConteoInventarioAndIdProducto(countId,product).orElseThrow(()->ExistenciaService.noEncontrado("El artículo no pertenece al conteo"));
        d.contar(counted); return dto(c);
    }

    Conteo confirmarConteo(JwtUser actor,Long branch,Long countId) {
        existenciaService.autorizar(actor,branch,"inventario.conteos");
        ConteoInventario count=conteos.findByIdConteoInventarioAndIdSucursal(countId,branch).orElseThrow(()->ExistenciaService.noEncontrado("Conteo inexistente"));
        if(count.getEstado().equals("CONFIRMADO")) return dto(count);
        if(!count.getEstado().equals("ABIERTO")) ExistenciaService.conflicto("El conteo no está abierto");
        List<DetalleConteoInventario> ds=detalles.findAllByIdConteoInventarioOrderByIdProducto(countId);
        if(ds.isEmpty()||ds.stream().anyMatch(d->d.getCantidadContada()==null)) ExistenciaService.conflicto("Completa el conteo físico de todos los artículos antes de confirmar");
        for(DetalleConteoInventario d:ds) {
            lotes.bloquearArticulo(branch,d.getIdProducto());
            BigDecimal delta=d.getCantidadContada().subtract(d.getCantidadSistema());
            if(delta.signum()>0) crearAjustePositivo(actor,branch,d,delta,countId);
            else if(delta.signum()<0) {
                existenciaService.vencerReservas(branch,d.getIdProducto());
                if(existenciaService.saldoInterno(branch,d.getIdProducto()).disponible().compareTo(delta.abs())<0)
                    ExistenciaService.conflicto("Libera las reservas activas antes de confirmar esta diferencia de conteo");
                retirarConteo(actor,branch,d.getIdProducto(),delta.abs(),countId);
            }
        }
        count.cerrar("CONFIRMADO",actor.userId()); return dto(count);
    }

    Conteo cancelarConteo(JwtUser actor,Long branch,Long countId) {
        existenciaService.autorizar(actor,branch,"inventario.conteos");
        ConteoInventario count=conteos.findByIdConteoInventarioAndIdSucursal(countId,branch).orElseThrow(()->ExistenciaService.noEncontrado("Conteo inexistente"));
        if(count.getEstado().equals("CANCELADO")) return dto(count);
        if(!count.getEstado().equals("ABIERTO")) ExistenciaService.conflicto("El conteo no está abierto");
        count.cerrar("CANCELADO",actor.userId()); return dto(count);
    }

    void crearAjustePositivo(JwtUser actor,Long branch,DetalleConteoInventario d,BigDecimal amount,Long countId) {
        ProductoCatalogo p=existenciaService.insumo(branch,d.getIdProducto()); LoteInventario lote=lotes.saveAndFlush(new LoteInventario(branch,d.getIdProducto(),amount,null,
                null,"Conteo #"+countId,"AJUSTE_POSITIVO"));
        movimientos.save(new MovimientoInventario(branch,d.getIdProducto(),lote.getIdLoteInventario(),"AJUSTE_POSITIVO",amount,
                "Conteo #"+countId,"Diferencia positiva del conteo",null,null));
    }

    void retirarConteo(JwtUser actor,Long branch,Long product,BigDecimal amount,Long countId) {
        List<LoteInventario> physical=lotes.lotesFisicosParaActualizar(branch,product);
        BigDecimal total=physical.stream().map(LoteInventario::getCantidadRestante).reduce(BigDecimal.ZERO,BigDecimal::add);
        if(total.compareTo(amount)<0) ExistenciaService.conflicto("El saldo cambió durante el conteo; vuelve a contar el artículo");
        BigDecimal left=amount;
        for(LoteInventario lot:physical){if(left.signum()==0)break;BigDecimal take=lot.getCantidadRestante().min(left);lot.consumir(take);left=left.subtract(take);
            movimientos.save(new MovimientoInventario(branch,product,lot.getIdLoteInventario(),"AJUSTE_NEGATIVO",take,"Conteo #"+countId,"Diferencia negativa del conteo",null,null));}
    }

    ConteoInventario conteoAbierto(Long branch,Long id){return conteos.findByIdConteoInventarioAndIdSucursal(id,branch).filter(c->c.getEstado().equals("ABIERTO")).orElseThrow(()->ExistenciaService.noEncontrado("Conteo abierto inexistente"));}

    Conteo dto(ConteoInventario c){return new Conteo(c.getIdConteoInventario(),c.getEstado(),c.getMotivo(),c.getFechaInicio(),c.getFechaCierre(),detalles.findAllByIdConteoInventarioOrderByIdProducto(c.getIdConteoInventario()).stream().map(d->new DetalleConteo(d.getIdProducto(),d.getCantidadSistema(),d.getCantidadContada(),d.getCantidadContada()==null?null:d.getCantidadContada().subtract(d.getCantidadSistema()))).toList());}
}
