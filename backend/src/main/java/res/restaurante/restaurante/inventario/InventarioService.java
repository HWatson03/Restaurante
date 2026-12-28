package res.restaurante.restaurante.inventario;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.acceso.AccesoService;
import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.catalogo.entidad.ProductoCatalogo;
import res.restaurante.restaurante.catalogo.entidad.UnidadMedida;
import res.restaurante.restaurante.catalogo.repositorio.ComponenteRecetaRepository;
import res.restaurante.restaurante.catalogo.repositorio.ProductoCatalogoRepository;
import res.restaurante.restaurante.catalogo.repositorio.RecetaVersionRepository;
import res.restaurante.restaurante.catalogo.repositorio.UnidadMedidaRepository;
import res.restaurante.restaurante.config.security.JwtUser;
import res.restaurante.restaurante.inventario.entidad.*;
import res.restaurante.restaurante.inventario.repositorio.*;
import res.restaurante.restaurante.ventas.entidad.DevolucionMovimientoInventario;
import res.restaurante.restaurante.ventas.repositorio.DevolucionMovimientoInventarioRepository;

import static res.restaurante.restaurante.inventario.InventarioDto.*;

@Service
public class InventarioService {
    private static final int MINUTOS_RESERVA=10;
    private final AccesoService acceso;
    private final SucursalRepository sucursales;
    private final ProductoCatalogoRepository productos;
    private final UnidadMedidaRepository unidades;
    private final LoteInventarioRepository lotes;
    private final MovimientoInventarioRepository movimientos;
    private final ReservaInventarioRepository reservas;
    private final ConteoInventarioRepository conteos;
    private final DetalleConteoInventarioRepository detalles;
    private final StockMinimoProductoRepository minimos;
    private final RecetaVersionRepository recetas;
    private final ComponenteRecetaRepository componentes;
    private final DevolucionMovimientoInventarioRepository devolucionMovimientos;

    public InventarioService(AccesoService acceso, SucursalRepository sucursales, ProductoCatalogoRepository productos,
            UnidadMedidaRepository unidades, LoteInventarioRepository lotes, MovimientoInventarioRepository movimientos,
            ReservaInventarioRepository reservas, ConteoInventarioRepository conteos,
            DetalleConteoInventarioRepository detalles, StockMinimoProductoRepository minimos, RecetaVersionRepository recetas,
            ComponenteRecetaRepository componentes,DevolucionMovimientoInventarioRepository devolucionMovimientos) {
        this.acceso=acceso; this.sucursales=sucursales; this.productos=productos; this.unidades=unidades;
        this.lotes=lotes; this.movimientos=movimientos; this.reservas=reservas; this.conteos=conteos;
        this.detalles=detalles; this.minimos=minimos; this.recetas=recetas; this.componentes=componentes;this.devolucionMovimientos=devolucionMovimientos;
    }

    @Transactional(readOnly=true)
    public Saldo saldo(JwtUser actor,Long branch,Long product) {
        autorizar(actor,branch,"inventario.consultar"); ProductoCatalogo p=insumo(branch,product);
        BigDecimal physical=nz(lotes.saldoFisico(branch,product));
        BigDecimal expired=nz(lotes.saldoVencido(branch,product,hoy()));
        BigDecimal reserved=nz(reservas.cantidadActiva(branch,product,Instant.now()));
        return new Saldo(branch,p.getIdProducto(),physical,reserved,nz(lotes.saldoVigente(branch,product,hoy())).subtract(reserved).max(BigDecimal.ZERO),expired);
    }

    @Transactional(readOnly=true)
    public void validarRecepcionParaGasto(JwtUser actor,Long branch,Long movementId) {
        autorizar(actor,branch,"inventario.entradas");
        MovimientoInventario movement=movimientos.findByIdMovimientoInventarioAndIdSucursal(movementId,branch)
                .orElseThrow(()->noEncontrado("La recepción no existe en esta sucursal"));
        if(!movement.getTipo().equals("ENTRADA"))invalido("El gasto solo puede vincularse a una recepción de inventario normal");
    }

    @Transactional
    public Movimiento registrarEntrada(JwtUser actor,Long branch,Long product,LoteSolicitud request,boolean inicial) {
        autorizar(actor,branch,"inventario.entradas"); ProductoCatalogo p=insumo(branch,product); validarCantidad(p,request.cantidad());
        String key=clave(request.claveIdempotencia()); lotes.bloquearArticulo(branch,product);
        var existing=movimientos.findAllByIdSucursalAndClaveIdempotenciaOrderByIdMovimientoInventario(branch,key);
        if(!existing.isEmpty()) {
            MovimientoInventario old=existing.stream().filter(m->m.getIdProducto().equals(product)).findFirst().orElse(null); if(old==null) conflicto("La Idempotency-Key ya se usó en otro artículo"); String expected=inicial?"STOCK_INICIAL":"ENTRADA";
            LoteInventario oldLot=old.getIdLoteInventario()==null?null:lotes.findById(old.getIdLoteInventario()).orElse(null);
            if(!old.getTipo().equals(expected)||old.getCantidad().compareTo(request.cantidad())!=0||oldLot==null
                    ||!java.util.Objects.equals(oldLot.getFechaVencimiento(),request.fechaVencimiento())
                    ||!java.util.Objects.equals(oldLot.getCodigoLoteExterno(),textoOpcional(request.codigoLoteExterno(),120))
                    ||!java.util.Objects.equals(oldLot.getReferencia(),textoOpcional(request.referencia(),160)))
                conflicto("La Idempotency-Key ya se usó con otro contenido");
            return dto(old);
        }
        if(inicial && movimientos.existsByIdSucursalAndIdProductoAndTipo(branch,product,"STOCK_INICIAL")) conflicto("El stock inicial ya fue registrado para este artículo");
        asegurarSinConteo(branch,product);
        String tipo=inicial?"STOCK_INICIAL":"ENTRADA";
        LoteInventario lote=lotes.saveAndFlush(new LoteInventario(branch,product,request.cantidad(),request.fechaVencimiento(),
                textoOpcional(request.codigoLoteExterno(),120),textoOpcional(request.referencia(),160),tipo));
        MovimientoInventario m=movimientos.save(new MovimientoInventario(branch,product,lote.getIdLoteInventario(),tipo,
                request.cantidad(),textoOpcional(request.referencia(),160),null,key,null));
        return dto(m);
    }

    @Transactional
    public List<Movimiento> registrarMerma(JwtUser actor,Long branch,Long product,OperacionSolicitud request) {
        autorizar(actor,branch,"inventario.mermas"); return consumir(actor,branch,product,request,"MERMA");
    }

    @Transactional
    public List<Movimiento> registrarConsumoInterno(JwtUser actor,Long branch,Long product,OperacionSolicitud request) {
        autorizar(actor,branch,"ventas.cobrar");return consumir(actor,branch,product,request,"CONSUMO");
    }

    @Transactional
    public List<Movimiento> reponerProductoDevuelto(JwtUser actor,Long branch,Long saleId,Long refundId,Long refundLineId,
            Long productId,BigDecimal quantity,String reason,String key){
        autorizar(actor,branch,"ventas.devolver");ProductoCatalogo product=insumo(branch,productId);
        if(!product.getTipo().equals("PRODUCTO"))invalido("Solo se repone inventario de productos vendibles directos");
        validarCantidad(product,quantity);String idempotency=clave(key);lotes.bloquearArticulo(branch,productId);asegurarSinConteo(branch,productId);
        List<MovimientoInventario> sources=movimientos.findAllByIdVentaAndIdProductoAndTipoOrderByIdMovimientoInventarioAsc(saleId,productId,"CONSUMO");
        BigDecimal remaining=quantity;List<Movimiento> out=new ArrayList<>();
        for(MovimientoInventario source:sources){
            if(remaining.signum()==0)break;
            BigDecimal already=devolucionMovimientos.cantidadDevueltaDesde(source.getIdMovimientoInventario());
            BigDecimal available=source.getCantidad().subtract(already).max(BigDecimal.ZERO);if(available.signum()==0)continue;
            BigDecimal restore=available.min(remaining);LoteInventario lot=lotes.findById(source.getIdLoteInventario()).orElseThrow(()->noEncontrado("Lote original de la venta inexistente"));
            if(!lot.getIdSucursal().equals(branch)||!lot.getIdProducto().equals(productId))conflicto("El lote original no corresponde al producto devuelto");
            if(lot.getFechaVencimiento()!=null&&lot.getFechaVencimiento().isBefore(hoy()))conflicto("No se repone un producto vencido al inventario disponible");
            lot.reponer(restore);String ref="Reposición devolución #"+refundId;String movementKey=idempotency+"-"+source.getIdMovimientoInventario();
            MovimientoInventario replenishment=movimientos.saveAndFlush(new MovimientoInventario(branch,productId,lot.getIdLoteInventario(),"REPOSICION",restore,ref,
                    texto(reason,240,"Motivo"),movementKey,source.getIdMovimientoInventario()));
            replenishment.asociarVenta(saleId);replenishment.asociarDevolucion(refundId);
            devolucionMovimientos.save(new DevolucionMovimientoInventario(refundLineId,source.getIdMovimientoInventario(),replenishment.getIdMovimientoInventario(),restore));
            out.add(dto(replenishment));remaining=remaining.subtract(restore);
        }
        if(remaining.signum()>0)conflicto("La cantidad a reponer supera el inventario directo descontado en la venta");
        return List.copyOf(out);
    }

    @Transactional
    public List<Movimiento> ajustar(JwtUser actor,Long branch,Long product,AjusteSolicitud request) {
        autorizar(actor,branch,"inventario.ajustes"); ProductoCatalogo p=insumo(branch,product); validarCantidad(p,request.cantidad());
        String key=clave(request.claveIdempotencia()); lotes.bloquearArticulo(branch,product);
        List<MovimientoInventario> replay=movimientos.findAllByIdSucursalAndIdProductoAndClaveIdempotenciaOrderByIdMovimientoInventario(branch,product,key);
        if(!replay.isEmpty()) return validarReintento(replay,request.incrementar()?"AJUSTE_POSITIVO":"AJUSTE_NEGATIVO",request.cantidad(),request.referencia(),request.motivo());
        asegurarSinConteo(branch,product);
        String reference=texto(request.referencia(),160,"Referencia"),reason=texto(request.motivo(),240,"Motivo");
        if(request.incrementar()) {
            LoteInventario lote=lotes.saveAndFlush(new LoteInventario(branch,product,request.cantidad(),null,null,
                    reference,"AJUSTE_POSITIVO"));
            return List.of(dto(movimientos.save(new MovimientoInventario(branch,product,lote.getIdLoteInventario(),"AJUSTE_POSITIVO",
                    request.cantidad(),reference,reason,key,null))));
        }
        vencerReservas(branch,product);
        if(saldoInterno(branch,product).disponible().compareTo(request.cantidad())<0) conflicto("Stock disponible insuficiente para el ajuste negativo");
        return retirar(actor,branch,product,request.cantidad(),"AJUSTE_NEGATIVO",reference,reason,key);
    }

    @Transactional
    public StockMinimo configurarStockMinimo(JwtUser actor,Long branch,Long product,BigDecimal quantity) {
        autorizar(actor,branch,"inventario.ajustes"); ProductoCatalogo p=insumo(branch,product);
        validarCantidadNoNegativa(p,quantity);
        var entity=minimos.findByIdSucursalAndIdProducto(branch,product).orElseGet(()->minimos.save(new StockMinimoProducto(branch,product,quantity)));
        entity.actualizar(quantity); return new StockMinimo(entity.getCantidadMinima());
    }

    @Transactional
    public Movimiento revertir(JwtUser actor,Long branch,Long movementId,String reason,String key) {
        autorizar(actor,branch,"inventario.ajustes");
        MovimientoInventario original=movimientos.findByIdMovimientoInventarioAndIdSucursal(movementId,branch)
                .orElseThrow(()->noEncontrado("Movimiento inexistente"));
        lotes.bloquearArticulo(branch,original.getIdProducto());
        String idempotency=clave(key);
        List<MovimientoInventario> replay=movimientos.findAllByIdSucursalAndIdProductoAndClaveIdempotenciaOrderByIdMovimientoInventario(branch,original.getIdProducto(),idempotency);
        String reference="Reversión #"+movementId; String why=texto(reason,240,"Motivo");
        if(!replay.isEmpty()) return validarReintento(replay,"AJUSTE_POSITIVO",original.getCantidad(),reference,why).getFirst();
        if(original.getIdMovimientoRevertido()!=null) conflicto("El movimiento ya fue revertido");
        asegurarSinConteo(branch,original.getIdProducto());
        boolean ingreso=Set.of("STOCK_INICIAL","ENTRADA","AJUSTE_POSITIVO","REPOSICION").contains(original.getTipo());
        String type=ingreso?"AJUSTE_NEGATIVO":"AJUSTE_POSITIVO";
        List<Movimiento> compensation;
        if(ingreso) {
            vencerReservas(branch,original.getIdProducto());
            if(saldoInterno(branch,original.getIdProducto()).disponible().compareTo(original.getCantidad())<0)
                conflicto("No se puede revertir el ingreso porque parte del stock ya fue utilizado o reservado");
            compensation=retirar(actor,branch,original.getIdProducto(),original.getCantidad(),type,reference,why,idempotency);
        } else {
            LoteInventario lote=lotes.saveAndFlush(new LoteInventario(branch,original.getIdProducto(),original.getCantidad(),null,null,
                    reference,type));
            compensation=List.of(dto(movimientos.save(new MovimientoInventario(branch,original.getIdProducto(),lote.getIdLoteInventario(),type,
                    original.getCantidad(),reference,why,idempotency,original.getIdMovimientoInventario()))));
        }
        original.marcarRevertido(compensation.getFirst().idMovimientoInventario());
        return compensation.getFirst();
    }

    @Transactional(readOnly=true)
    public List<Alerta> alertas(JwtUser actor,Long branch) {
        autorizar(actor,branch,"inventario.consultar"); LocalDate today=hoy(); List<Alerta> out=new ArrayList<>();
        for(LoteInventario lote:lotes.findAllByIdSucursalAndFechaVencimientoBetweenAndCantidadRestanteGreaterThanOrderByFechaVencimientoAsc(
                branch,today,today.plusDays(30),BigDecimal.ZERO)) {
            productos.findByIdProductoAndIdSucursal(lote.getIdProducto(),branch).ifPresent(p->out.add(new Alerta("VENCIMIENTO",
                    p.getIdProducto(),p.getNombre(),lote.getCantidadRestante(),lote.getFechaVencimiento(),"Lote próximo a vencer")));
        }
        for(StockMinimoProducto minimum:minimos.findAllByIdSucursalOrderByIdProducto(branch)) {
            ProductoCatalogo p=insumo(branch,minimum.getIdProducto()); Saldo current=saldoInterno(branch,p.getIdProducto());
            if(current.disponible().compareTo(minimum.getCantidadMinima())<=0) out.add(new Alerta("STOCK_MINIMO",p.getIdProducto(),p.getNombre(),
                    current.disponible(),null,"Stock disponible igual o inferior al mínimo configurado"));
        }
        return List.copyOf(out);
    }

    @Transactional
    public Reserva reservar(JwtUser actor,Long branch,Long product,ReservaSolicitud request) {
        autorizar(actor,branch,"ventas.cobrar"); ProductoCatalogo p=insumo(branch,product); validarCantidad(p,request.cantidad());
        String key=clave(request.claveIdempotencia()); lotes.bloquearArticulo(branch,product);
        var existing=reservas.findByIdSucursalAndClaveIdempotencia(branch,key);
        if(existing.isPresent()) {
            ReservaInventario old=existing.get();
            if(!old.getIdProducto().equals(product)||old.getCantidad().compareTo(request.cantidad())!=0
                    ||!old.getReferencia().equals(request.referencia().trim()))
                conflicto("La Idempotency-Key ya se usó con otro contenido");
            if(old.getEstado().equals("ACTIVA")&&!old.getFechaExpiracion().isAfter(Instant.now())) old.transicionar("VENCIDA");
            return dto(old);
        }
        asegurarSinConteo(branch,product); vencerReservas(branch,product);
        Saldo saldo=saldoInterno(branch,product);
        if(saldo.disponible().compareTo(request.cantidad())<0) conflicto("Stock disponible insuficiente para reservar");
        ReservaInventario r=reservas.save(new ReservaInventario(branch,product,request.cantidad(),
                texto(request.referencia(),160,"Referencia"),key,Instant.now().plusSeconds(MINUTOS_RESERVA*60L)));
        return dto(r);
    }

    @Transactional
    public Reserva liberarReserva(JwtUser actor,Long branch,Long idReserva) {
        autorizar(actor,branch,"ventas.cobrar");
        ReservaInventario r=reservas.findByIdReservaInventarioAndIdSucursal(idReserva,branch).orElseThrow(()->noEncontrado("Reserva inexistente"));
        lotes.bloquearArticulo(branch,r.getIdProducto()); asegurarSinConteo(branch,r.getIdProducto());
        if(r.getEstado().equals("ACTIVA")) r.transicionar("LIBERADA");
        return dto(r);
    }

    @Transactional
    public List<Movimiento> consumirReserva(JwtUser actor,Long branch,Long idReserva,String key) {
        autorizar(actor,branch,"ventas.cobrar");
        ReservaInventario r=reservas.findByIdReservaInventarioAndIdSucursal(idReserva,branch).orElseThrow(()->noEncontrado("Reserva inexistente"));
        lotes.bloquearArticulo(branch,r.getIdProducto());
        List<MovimientoInventario> replay=movimientos.findAllByIdSucursalAndIdProductoAndClaveIdempotenciaOrderByIdMovimientoInventario(branch,r.getIdProducto(),clave(key));
        if(!replay.isEmpty()) return validarReintento(replay,"CONSUMO",r.getCantidad(),r.getReferencia(),null);
        if(r.getEstado().equals("CONSUMIDA")) conflicto("La reserva ya fue consumida con otra clave de idempotencia");
        if(!r.getEstado().equals("ACTIVA")||!r.getFechaExpiracion().isAfter(Instant.now())) { if(r.getEstado().equals("ACTIVA"))r.transicionar("VENCIDA"); conflicto("La reserva ya no está activa"); }
        asegurarSinConteo(branch,r.getIdProducto());
        List<Movimiento> result=retirar(actor,branch,r.getIdProducto(),r.getCantidad(),"CONSUMO",
                r.getReferencia()+"#reserva:"+r.getIdReservaInventario(),"Reserva #"+r.getIdReservaInventario(),clave(key));
        r.transicionar("CONSUMIDA"); return result;
    }

    @Transactional
    public List<Movimiento> consumirReceta(JwtUser actor,Long branch,Long product,Long versionId,
            BigDecimal porciones,String referencia,String key) {
        autorizar(actor,branch,"ventas.cobrar");
        if(porciones==null||porciones.signum()<=0||porciones.scale()>6) invalido("Las porciones deben ser positivas y tener hasta seis decimales");
        String idempotency=clave(key);
        ProductoCatalogo menu=productos.findByIdProductoAndIdSucursal(product,branch).filter(p->p.isActivo()&&!p.isArchivado())
                .orElseThrow(()->noEncontrado("Producto de receta inexistente en esta sucursal"));
        if("INSUMO".equals(menu.getTipo())) invalido("La preparación requiere un producto de menú");
        var receta=recetas.findByIdRecetaVersionAndIdProducto(versionId,product).orElseThrow(()->noEncontrado("Versión de receta inexistente"));
        List<MovimientoInventario> replay=movimientos.findAllByIdSucursalAndClaveIdempotenciaOrderByIdMovimientoInventario(branch,idempotency);
        if(!replay.isEmpty()) {
            String reason="Preparación receta v"+receta.getNumeroVersion(); String ref=texto(referencia,160,"Referencia");
            java.util.Map<Long,BigDecimal> expected=new java.util.HashMap<>();
            for(var c:componentes.findAllByIdRecetaVersionOrderByOrdenAsc(receta.getIdRecetaVersion()))
                expected.merge(c.getIdProductoInsumo(),c.getCantidad().multiply(porciones).stripTrailingZeros(),BigDecimal::add);
            java.util.Map<Long,BigDecimal> actual=new java.util.HashMap<>();
            for(MovimientoInventario m:replay) {
                if(!m.getTipo().equals("PREPARACION")||!java.util.Objects.equals(m.getReferencia(),ref)||!java.util.Objects.equals(m.getMotivo(),reason))
                    conflicto("La Idempotency-Key ya se usó con otro contenido");
                actual.merge(m.getIdProducto(),m.getCantidad(),BigDecimal::add);
            }
            if(actual.size()!=expected.size()||expected.entrySet().stream().anyMatch(e->actual.get(e.getKey())==null||actual.get(e.getKey()).compareTo(e.getValue())!=0))
                conflicto("La Idempotency-Key ya se usó con otro contenido");
            return replay.stream().map(this::dto).toList();
        }
        List<Movimiento> result=new ArrayList<>();
        for(var c:componentes.findAllByIdRecetaVersionOrderByOrdenAsc(receta.getIdRecetaVersion()).stream()
                .sorted(java.util.Comparator.comparing(res.restaurante.restaurante.catalogo.entidad.ComponenteReceta::getIdProductoInsumo)).toList()) {
            insumo(branch,c.getIdProductoInsumo());
            BigDecimal cantidad=c.getCantidad().multiply(porciones).stripTrailingZeros();
            OperacionSolicitud req=new OperacionSolicitud(cantidad,texto(referencia,160,"Referencia"),"Preparación receta v"+receta.getNumeroVersion(),idempotency);
            result.addAll(consumir(actor,branch,c.getIdProductoInsumo(),req,"PREPARACION"));
        }
        return List.copyOf(result);
    }

    @Transactional
    public Conteo iniciarConteo(JwtUser actor,Long branch,ConteoSolicitud request) {
        autorizar(actor,branch,"inventario.conteos");
        if(request.idProductos()==null||request.idProductos().isEmpty()||request.idProductos().size()>1000) invalido("El conteo debe incluir entre 1 y 1000 artículos");
        if(new HashSet<>(request.idProductos()).size()!=request.idProductos().size()) invalido("No repitas artículos en el conteo");
        String reason=texto(request.motivo(),240,"Motivo");
        String key=clave(request.claveIdempotencia()); conteos.bloquearIdempotencia(branch,key);
        var prior=conteos.findByIdSucursalAndClaveIdempotencia(branch,key);
        if(prior.isPresent()) {
            List<Long> original=detalles.findAllByIdConteoInventarioOrderByIdProducto(prior.get().getIdConteoInventario()).stream().map(DetalleConteoInventario::getIdProducto).toList();
            if(!prior.get().getMotivo().equals(reason)||!original.equals(request.idProductos().stream().sorted().toList()))
                conflicto("La Idempotency-Key ya se usó con otro contenido");
            return dto(prior.get());
        }
        for(Long id:request.idProductos().stream().sorted().toList()) { insumo(branch,id); lotes.bloquearArticulo(branch,id); asegurarSinConteo(branch,id); vencerReservas(branch,id); }
        ConteoInventario count=conteos.saveAndFlush(new ConteoInventario(branch,reason,key));
        for(Long id:request.idProductos()) detalles.save(new DetalleConteoInventario(count.getIdConteoInventario(),id,nz(lotes.saldoFisico(branch,id))));
        return dto(count);
    }

    @Transactional
    public Conteo ingresarConteo(JwtUser actor,Long branch,Long countId,Long product,BigDecimal counted) {
        autorizar(actor,branch,"inventario.conteos"); ConteoInventario c=conteoAbierto(branch,countId);
        if(counted==null||counted.signum()<0||counted.scale()>6) invalido("La cantidad contada debe ser cero o mayor y tener hasta seis decimales");
        ProductoCatalogo p=insumo(branch,product); validarCantidadNoNegativa(p,counted);
        DetalleConteoInventario d=detalles.findByIdConteoInventarioAndIdProducto(countId,product).orElseThrow(()->noEncontrado("El artículo no pertenece al conteo"));
        d.contar(counted); return dto(c);
    }

    @Transactional
    public Conteo confirmarConteo(JwtUser actor,Long branch,Long countId) {
        autorizar(actor,branch,"inventario.conteos");
        ConteoInventario count=conteos.findByIdConteoInventarioAndIdSucursal(countId,branch).orElseThrow(()->noEncontrado("Conteo inexistente"));
        if(count.getEstado().equals("CONFIRMADO")) return dto(count);
        if(!count.getEstado().equals("ABIERTO")) conflicto("El conteo no está abierto");
        List<DetalleConteoInventario> ds=detalles.findAllByIdConteoInventarioOrderByIdProducto(countId);
        if(ds.isEmpty()||ds.stream().anyMatch(d->d.getCantidadContada()==null)) conflicto("Completa el conteo físico de todos los artículos antes de confirmar");
        for(DetalleConteoInventario d:ds) {
            lotes.bloquearArticulo(branch,d.getIdProducto());
            BigDecimal delta=d.getCantidadContada().subtract(d.getCantidadSistema());
            if(delta.signum()>0) crearAjustePositivo(actor,branch,d,delta,countId);
            else if(delta.signum()<0) {
                vencerReservas(branch,d.getIdProducto());
                if(saldoInterno(branch,d.getIdProducto()).disponible().compareTo(delta.abs())<0)
                    conflicto("Libera las reservas activas antes de confirmar esta diferencia de conteo");
                retirarConteo(actor,branch,d.getIdProducto(),delta.abs(),countId);
            }
        }
        count.cerrar("CONFIRMADO",actor.userId()); return dto(count);
    }

    @Transactional
    public Conteo cancelarConteo(JwtUser actor,Long branch,Long countId) {
        autorizar(actor,branch,"inventario.conteos");
        ConteoInventario count=conteos.findByIdConteoInventarioAndIdSucursal(countId,branch).orElseThrow(()->noEncontrado("Conteo inexistente"));
        if(count.getEstado().equals("CANCELADO")) return dto(count);
        if(!count.getEstado().equals("ABIERTO")) conflicto("El conteo no está abierto");
        count.cerrar("CANCELADO",actor.userId()); return dto(count);
    }

    @Transactional(readOnly=true)
    public List<Movimiento> movimientos(JwtUser actor,Long branch,Long product,int page,int size) {
        autorizar(actor,branch,"inventario.consultar"); insumo(branch,product);
        if(page<0||size<1||size>100) invalido("Paginación inválida");
        return movimientos.findAllByIdSucursalAndIdProductoOrderByFechaCreacionDesc(branch,product,PageRequest.of(page,size)).getContent().stream().map(this::dto).toList();
    }

    @Transactional
    public List<Movimiento> prepararPiezas(JwtUser actor, Long branch, Long product, OperacionSolicitud request) {
        autorizar(actor,branch,"cocina.preparar");
        return consumir(actor,branch,product,request,"PREPARACION");
    }

    private List<Movimiento> consumir(JwtUser actor,Long branch,Long product,OperacionSolicitud req,String type) {
        ProductoCatalogo p=insumo(branch,product); validarCantidad(p,req.cantidad()); String key=clave(req.claveIdempotencia());
        lotes.bloquearArticulo(branch,product);
        List<MovimientoInventario> replay=movimientos.findAllByIdSucursalAndIdProductoAndClaveIdempotenciaOrderByIdMovimientoInventario(branch,product,key);
        if(!replay.isEmpty()) return validarReintento(replay,type,req.cantidad(),req.referencia(),req.motivo());
        asegurarSinConteo(branch,product); vencerReservas(branch,product);
        Saldo saldo=saldoInterno(branch,product); if(saldo.disponible().compareTo(req.cantidad())<0) conflicto("Stock disponible insuficiente");
        return retirar(actor,branch,product,req.cantidad(),type,texto(req.referencia(),160,"Referencia"),
                textoOpcional(req.motivo(),240),key);
    }

    private List<Movimiento> retirar(JwtUser actor,Long branch,Long product,BigDecimal cantidad,String type,
            String reference,String reason,String key) {
        List<LoteInventario> eligible=lotes.lotesDisponiblesParaActualizar(branch,product,hoy());
        BigDecimal total=eligible.stream().map(LoteInventario::getCantidadRestante).reduce(BigDecimal.ZERO,BigDecimal::add);
        if(total.compareTo(cantidad)<0) conflicto("Stock vigente insuficiente; no se consumen lotes vencidos");
        BigDecimal left=cantidad; List<Movimiento> out=new ArrayList<>();
        for(LoteInventario lote:eligible) {
            if(left.signum()==0) break; BigDecimal take=lote.getCantidadRestante().min(left);
            lote.consumir(take); left=left.subtract(take);
            out.add(dto(movimientos.save(new MovimientoInventario(branch,product,lote.getIdLoteInventario(),type,take,reference,reason,key,null))));
        }
        return List.copyOf(out);
    }

    private void crearAjustePositivo(JwtUser actor,Long branch,DetalleConteoInventario d,BigDecimal amount,Long countId) {
        ProductoCatalogo p=insumo(branch,d.getIdProducto()); LoteInventario lote=lotes.saveAndFlush(new LoteInventario(branch,d.getIdProducto(),amount,null,
                null,"Conteo #"+countId,"AJUSTE_POSITIVO"));
        movimientos.save(new MovimientoInventario(branch,d.getIdProducto(),lote.getIdLoteInventario(),"AJUSTE_POSITIVO",amount,
                "Conteo #"+countId,"Diferencia positiva del conteo",null,null));
    }
    private void retirarConteo(JwtUser actor,Long branch,Long product,BigDecimal amount,Long countId) {
        List<LoteInventario> physical=lotes.lotesFisicosParaActualizar(branch,product);
        BigDecimal total=physical.stream().map(LoteInventario::getCantidadRestante).reduce(BigDecimal.ZERO,BigDecimal::add);
        if(total.compareTo(amount)<0) conflicto("El saldo cambió durante el conteo; vuelve a contar el artículo");
        BigDecimal left=amount;
        for(LoteInventario lot:physical){if(left.signum()==0)break;BigDecimal take=lot.getCantidadRestante().min(left);lot.consumir(take);left=left.subtract(take);
            movimientos.save(new MovimientoInventario(branch,product,lot.getIdLoteInventario(),"AJUSTE_NEGATIVO",take,"Conteo #"+countId,"Diferencia negativa del conteo",null,null));}
    }
    private void vencerReservas(Long branch,Long product) {
        reservas.findAllByIdSucursalAndIdProductoAndEstadoAndFechaExpiracionLessThanEqual(branch,product,"ACTIVA",Instant.now()).forEach(r->r.transicionar("VENCIDA"));
    }
    private Saldo saldoInterno(Long branch,Long product) {
        BigDecimal physical=nz(lotes.saldoFisico(branch,product));
        BigDecimal expired=nz(lotes.saldoVencido(branch,product,hoy()));
        BigDecimal reserved=nz(reservas.cantidadActiva(branch,product,Instant.now())); BigDecimal usable=nz(lotes.saldoVigente(branch,product,hoy()));
        return new Saldo(branch,product,physical,reserved,usable.subtract(reserved).max(BigDecimal.ZERO),expired);
    }
    private void asegurarSinConteo(Long branch,Long product){if(detalles.articuloEnConteoAbierto(branch,product)>0)conflicto("El artículo está pausado por un conteo físico abierto");}
    private ConteoInventario conteoAbierto(Long branch,Long id){return conteos.findByIdConteoInventarioAndIdSucursal(id,branch).filter(c->c.getEstado().equals("ABIERTO")).orElseThrow(()->noEncontrado("Conteo abierto inexistente"));}
    private ProductoCatalogo insumo(Long branch,Long product){
        ProductoCatalogo p=productos.findByIdProductoAndIdSucursal(product,branch).filter(x->x.isActivo()&&!x.isArchivado())
                .orElseThrow(()->noEncontrado("Artículo inexistente en esta sucursal"));
        if(!Set.of("INSUMO","PRODUCTO").contains(p.getTipo())||p.getIdUnidadBase()==null) invalido("Solo se controla inventario para insumos o productos vendibles con unidad base");
        return p;
    }
    private void validarCantidad(ProductoCatalogo p,BigDecimal q){
        if(q==null||q.signum()<=0||q.precision()>18||q.stripTrailingZeros().scale()>unidad(p.getIdUnidadBase()).getEscala()) invalido("Cantidad inválida para la precisión de la unidad base");
    }
    private void validarCantidadNoNegativa(ProductoCatalogo p,BigDecimal q){
        if(q==null||q.signum()<0||q.precision()>18||q.stripTrailingZeros().scale()>unidad(p.getIdUnidadBase()).getEscala()) invalido("Cantidad contada inválida para la precisión de la unidad base");
    }
    private UnidadMedida unidad(Long id){return unidades.findById(id).orElseThrow(()->noEncontrado("Unidad inexistente"));}
    private void autorizar(JwtUser actor,Long branch,String permission){
        if(branch==null||branch<=0)invalido("Sucursal inválida");
        sucursales.findByIdSucursalAndActivaTrue(branch).orElseThrow(()->noEncontrado("Sucursal inexistente o inactiva"));
        if(!acceso.permisos(actor.userId(),branch).contains(permission))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Permiso insuficiente para la sucursal indicada");
    }
    private Conteo dto(ConteoInventario c){return new Conteo(c.getIdConteoInventario(),c.getEstado(),c.getMotivo(),c.getFechaInicio(),c.getFechaCierre(),detalles.findAllByIdConteoInventarioOrderByIdProducto(c.getIdConteoInventario()).stream().map(d->new DetalleConteo(d.getIdProducto(),d.getCantidadSistema(),d.getCantidadContada(),d.getCantidadContada()==null?null:d.getCantidadContada().subtract(d.getCantidadSistema()))).toList());}
    private Movimiento dto(MovimientoInventario m){return new Movimiento(m.getIdMovimientoInventario(),m.getIdProducto(),m.getIdLoteInventario(),m.getTipo(),m.getCantidad(),m.getReferencia(),m.getMotivo(),m.getFechaCreacion());}
    private List<Movimiento> validarReintento(List<MovimientoInventario> previous,String type,BigDecimal amount,String reference,String reason){
        BigDecimal total=previous.stream().map(MovimientoInventario::getCantidad).reduce(BigDecimal.ZERO,BigDecimal::add);
        if(previous.stream().anyMatch(m->!m.getTipo().equals(type)||!java.util.Objects.equals(m.getReferencia(),reference==null?null:reference.trim())
                ||!java.util.Objects.equals(m.getMotivo(),textoOpcional(reason,240)))||total.compareTo(amount)!=0)
            conflicto("La Idempotency-Key ya se usó con otro contenido");
        return previous.stream().map(this::dto).toList();
    }
    private Reserva dto(ReservaInventario r){return new Reserva(r.getIdReservaInventario(),r.getIdProducto(),r.getCantidad(),r.getEstado(),r.getReferencia(),r.getFechaExpiracion());}
    private String clave(String s){return texto(s,100,"Clave de idempotencia");}
    private LocalDate hoy(){return LocalDate.now(java.time.ZoneId.of("America/La_Paz"));}
    private String texto(String s,int max,String label){if(s==null||s.isBlank()||s.trim().length()>max)invalido(label+" inválida");return s.trim();}
    private String textoOpcional(String s,int max){if(s==null||s.isBlank())return null;if(s.trim().length()>max)invalido("Texto excede longitud máxima");return s.trim();}
    private BigDecimal nz(BigDecimal b){return b==null?BigDecimal.ZERO:b;}
    private static void invalido(String m){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}
    private static void conflicto(String m){throw new ResponseStatusException(HttpStatus.CONFLICT,m);}
    private static ResponseStatusException noEncontrado(String m){return new ResponseStatusException(HttpStatus.NOT_FOUND,m);}
}
