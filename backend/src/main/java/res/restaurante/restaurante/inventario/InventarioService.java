package res.restaurante.restaurante.inventario;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import res.restaurante.restaurante.catalogo.entidad.ProductoCatalogo;
import res.restaurante.restaurante.catalogo.repositorio.ProductoCatalogoRepository;
import res.restaurante.restaurante.config.security.JwtUser;
import res.restaurante.restaurante.inventario.entidad.*;
import res.restaurante.restaurante.inventario.repositorio.*;
import res.restaurante.restaurante.ventas.entidad.DevolucionMovimientoInventario;
import res.restaurante.restaurante.ventas.repositorio.DevolucionMovimientoInventarioRepository;

import static res.restaurante.restaurante.inventario.InventarioDto.*;

@Service
@RequiredArgsConstructor
public class InventarioService {
    private final ProductoCatalogoRepository productos;
    private final LoteInventarioRepository lotes;
    private final MovimientoInventarioRepository movimientos;
    private final ReservaInventarioRepository reservas;
    private final StockMinimoProductoRepository minimos;
    private final DevolucionMovimientoInventarioRepository devolucionMovimientos;
    private final ConteoService conteoService;
    private final ExistenciaService existenciaService;
    private final PreparacionService preparacionService;
    private final ReservaService reservaService;

    @Transactional(readOnly=true)
    public Saldo saldo(JwtUser actor,Long branch,Long product) {
        existenciaService.autorizar(actor,branch,"inventario.consultar"); ProductoCatalogo p=existenciaService.insumo(branch,product);
        BigDecimal physical=existenciaService.nz(lotes.saldoFisico(branch,product));
        BigDecimal expired=existenciaService.nz(lotes.saldoVencido(branch,product,existenciaService.hoy()));
        BigDecimal reserved=existenciaService.nz(reservas.cantidadActiva(branch,product,Instant.now()));
        return new Saldo(branch,p.getIdProducto(),physical,reserved,existenciaService.nz(lotes.saldoVigente(branch,product,existenciaService.hoy())).subtract(reserved).max(BigDecimal.ZERO),expired);
    }

    @Transactional(readOnly=true)
    public void validarRecepcionParaGasto(JwtUser actor,Long branch,Long movementId) {
        existenciaService.autorizar(actor,branch,"inventario.entradas");
        MovimientoInventario movement=movimientos.findByIdMovimientoInventarioAndIdSucursal(movementId,branch)
                .orElseThrow(()->ExistenciaService.noEncontrado("La recepción no existe en esta sucursal"));
        if(!movement.getTipo().equals("ENTRADA"))ExistenciaService.invalido("El gasto solo puede vincularse a una recepción de inventario normal");
    }

    @Transactional
    public Movimiento registrarEntrada(JwtUser actor,Long branch,Long product,LoteSolicitud request,boolean inicial) {
        existenciaService.autorizar(actor,branch,"inventario.entradas"); ProductoCatalogo p=existenciaService.insumo(branch,product); existenciaService.validarCantidad(p,request.cantidad());
        String key=existenciaService.clave(request.claveIdempotencia()); lotes.bloquearArticulo(branch,product);
        var existing=movimientos.findAllByIdSucursalAndClaveIdempotenciaOrderByIdMovimientoInventario(branch,key);
        if(!existing.isEmpty()) {
            MovimientoInventario old=existing.stream().filter(m->m.getIdProducto().equals(product)).findFirst().orElse(null); if(old==null) ExistenciaService.conflicto("La Idempotency-Key ya se usó en otro artículo"); String expected=inicial?"STOCK_INICIAL":"ENTRADA";
            LoteInventario oldLot=old.getIdLoteInventario()==null?null:lotes.findById(old.getIdLoteInventario()).orElse(null);
            if(!old.getTipo().equals(expected)||old.getCantidad().compareTo(request.cantidad())!=0||oldLot==null
                    ||!java.util.Objects.equals(oldLot.getFechaVencimiento(),request.fechaVencimiento())
                    ||!java.util.Objects.equals(oldLot.getCodigoLoteExterno(),existenciaService.textoOpcional(request.codigoLoteExterno(),120))
                    ||!java.util.Objects.equals(oldLot.getReferencia(),existenciaService.textoOpcional(request.referencia(),160)))
                ExistenciaService.conflicto("La Idempotency-Key ya se usó con otro contenido");
            return existenciaService.dto(old);
        }
        if(inicial && movimientos.existsByIdSucursalAndIdProductoAndTipo(branch,product,"STOCK_INICIAL")) ExistenciaService.conflicto("El stock inicial ya fue registrado para este artículo");
        existenciaService.asegurarSinConteo(branch,product);
        String tipo=inicial?"STOCK_INICIAL":"ENTRADA";
        LoteInventario lote=lotes.saveAndFlush(new LoteInventario(branch,product,request.cantidad(),request.fechaVencimiento(),
                existenciaService.textoOpcional(request.codigoLoteExterno(),120),existenciaService.textoOpcional(request.referencia(),160),tipo));
        MovimientoInventario m=movimientos.save(new MovimientoInventario(branch,product,lote.getIdLoteInventario(),tipo,
                request.cantidad(),existenciaService.textoOpcional(request.referencia(),160),null,key,null));
        return existenciaService.dto(m);
    }

    @Transactional
    public List<Movimiento> registrarMerma(JwtUser actor,Long branch,Long product,OperacionSolicitud request) {
        existenciaService.autorizar(actor,branch,"inventario.mermas"); return existenciaService.consumir(actor,branch,product,request,"MERMA");
    }

    @Transactional
    public List<Movimiento> registrarConsumoInterno(JwtUser actor,Long branch,Long product,OperacionSolicitud request) {
        existenciaService.autorizar(actor,branch,"ventas.cobrar");return existenciaService.consumir(actor,branch,product,request,"CONSUMO");
    }

    @Transactional
    public List<Movimiento> reponerProductoDevuelto(JwtUser actor,Long branch,Long saleId,Long refundId,Long refundLineId,
            Long productId,BigDecimal quantity,String reason,String key){
        existenciaService.autorizar(actor,branch,"ventas.devolver");ProductoCatalogo product=existenciaService.insumo(branch,productId);
        if(!product.getTipo().equals("PRODUCTO"))ExistenciaService.invalido("Solo se repone inventario de productos vendibles directos");
        existenciaService.validarCantidad(product,quantity);String idempotency=existenciaService.clave(key);lotes.bloquearArticulo(branch,productId);existenciaService.asegurarSinConteo(branch,productId);
        List<MovimientoInventario> sources=movimientos.findAllByIdVentaAndIdProductoAndTipoOrderByIdMovimientoInventarioAsc(saleId,productId,"CONSUMO");
        BigDecimal remaining=quantity;List<Movimiento> out=new ArrayList<>();
        for(MovimientoInventario source:sources){
            if(remaining.signum()==0)break;
            BigDecimal already=devolucionMovimientos.cantidadDevueltaDesde(source.getIdMovimientoInventario());
            BigDecimal available=source.getCantidad().subtract(already).max(BigDecimal.ZERO);if(available.signum()==0)continue;
            BigDecimal restore=available.min(remaining);LoteInventario lot=lotes.findById(source.getIdLoteInventario()).orElseThrow(()->ExistenciaService.noEncontrado("Lote original de la venta inexistente"));
            if(!lot.getIdSucursal().equals(branch)||!lot.getIdProducto().equals(productId))ExistenciaService.conflicto("El lote original no corresponde al producto devuelto");
            if(lot.getFechaVencimiento()!=null&&lot.getFechaVencimiento().isBefore(existenciaService.hoy()))ExistenciaService.conflicto("No se repone un producto vencido al inventario disponible");
            lot.reponer(restore);String ref="Reposición devolución #"+refundId;String movementKey=idempotency+"-"+source.getIdMovimientoInventario();
            MovimientoInventario replenishment=movimientos.saveAndFlush(new MovimientoInventario(branch,productId,lot.getIdLoteInventario(),"REPOSICION",restore,ref,
                    existenciaService.texto(reason,240,"Motivo"),movementKey,source.getIdMovimientoInventario()));
            replenishment.asociarVenta(saleId);replenishment.asociarDevolucion(refundId);
            devolucionMovimientos.save(new DevolucionMovimientoInventario(refundLineId,source.getIdMovimientoInventario(),replenishment.getIdMovimientoInventario(),restore));
            out.add(existenciaService.dto(replenishment));remaining=remaining.subtract(restore);
        }
        if(remaining.signum()>0)ExistenciaService.conflicto("La cantidad a reponer supera el inventario directo descontado en la venta");
        return List.copyOf(out);
    }

    @Transactional
    public List<Movimiento> ajustar(JwtUser actor,Long branch,Long product,AjusteSolicitud request) {
        existenciaService.autorizar(actor,branch,"inventario.ajustes"); ProductoCatalogo p=existenciaService.insumo(branch,product); existenciaService.validarCantidad(p,request.cantidad());
        String key=existenciaService.clave(request.claveIdempotencia()); lotes.bloquearArticulo(branch,product);
        List<MovimientoInventario> replay=movimientos.findAllByIdSucursalAndIdProductoAndClaveIdempotenciaOrderByIdMovimientoInventario(branch,product,key);
        if(!replay.isEmpty()) return existenciaService.validarReintento(replay,request.incrementar()?"AJUSTE_POSITIVO":"AJUSTE_NEGATIVO",request.cantidad(),request.referencia(),request.motivo());
        existenciaService.asegurarSinConteo(branch,product);
        String reference=existenciaService.texto(request.referencia(),160,"Referencia"),reason=existenciaService.texto(request.motivo(),240,"Motivo");
        if(request.incrementar()) {
            LoteInventario lote=lotes.saveAndFlush(new LoteInventario(branch,product,request.cantidad(),null,null,
                    reference,"AJUSTE_POSITIVO"));
            return List.of(existenciaService.dto(movimientos.save(new MovimientoInventario(branch,product,lote.getIdLoteInventario(),"AJUSTE_POSITIVO",
                    request.cantidad(),reference,reason,key,null))));
        }
        existenciaService.vencerReservas(branch,product);
        if(existenciaService.saldoInterno(branch,product).disponible().compareTo(request.cantidad())<0) ExistenciaService.conflicto("Stock disponible insuficiente para el ajuste negativo");
        return existenciaService.retirar(actor,branch,product,request.cantidad(),"AJUSTE_NEGATIVO",reference,reason,key);
    }

    @Transactional
    public StockMinimo configurarStockMinimo(JwtUser actor,Long branch,Long product,BigDecimal quantity) {
        existenciaService.autorizar(actor,branch,"inventario.ajustes"); ProductoCatalogo p=existenciaService.insumo(branch,product);
        existenciaService.validarCantidadNoNegativa(p,quantity);
        var entity=minimos.findByIdSucursalAndIdProducto(branch,product).orElseGet(()->minimos.save(new StockMinimoProducto(branch,product,quantity)));
        entity.actualizar(quantity); return new StockMinimo(entity.getCantidadMinima());
    }

    @Transactional
    public Movimiento revertir(JwtUser actor,Long branch,Long movementId,String reason,String key) {
        existenciaService.autorizar(actor,branch,"inventario.ajustes");
        MovimientoInventario original=movimientos.findByIdMovimientoInventarioAndIdSucursal(movementId,branch)
                .orElseThrow(()->ExistenciaService.noEncontrado("Movimiento inexistente"));
        lotes.bloquearArticulo(branch,original.getIdProducto());
        String idempotency=existenciaService.clave(key);
        List<MovimientoInventario> replay=movimientos.findAllByIdSucursalAndIdProductoAndClaveIdempotenciaOrderByIdMovimientoInventario(branch,original.getIdProducto(),idempotency);
        String reference="Reversión #"+movementId; String why=existenciaService.texto(reason,240,"Motivo");
        if(!replay.isEmpty()) return existenciaService.validarReintento(replay,"AJUSTE_POSITIVO",original.getCantidad(),reference,why).getFirst();
        if(original.getIdMovimientoRevertido()!=null) ExistenciaService.conflicto("El movimiento ya fue revertido");
        existenciaService.asegurarSinConteo(branch,original.getIdProducto());
        boolean ingreso=Set.of("STOCK_INICIAL","ENTRADA","AJUSTE_POSITIVO","REPOSICION").contains(original.getTipo());
        String type=ingreso?"AJUSTE_NEGATIVO":"AJUSTE_POSITIVO";
        List<Movimiento> compensation;
        if(ingreso) {
            existenciaService.vencerReservas(branch,original.getIdProducto());
            if(existenciaService.saldoInterno(branch,original.getIdProducto()).disponible().compareTo(original.getCantidad())<0)
                ExistenciaService.conflicto("No se puede revertir el ingreso porque parte del stock ya fue utilizado o reservado");
            compensation=existenciaService.retirar(actor,branch,original.getIdProducto(),original.getCantidad(),type,reference,why,idempotency);
        } else {
            LoteInventario lote=lotes.saveAndFlush(new LoteInventario(branch,original.getIdProducto(),original.getCantidad(),null,null,
                    reference,type));
            compensation=List.of(existenciaService.dto(movimientos.save(new MovimientoInventario(branch,original.getIdProducto(),lote.getIdLoteInventario(),type,
                    original.getCantidad(),reference,why,idempotency,original.getIdMovimientoInventario()))));
        }
        original.marcarRevertido(compensation.getFirst().idMovimientoInventario());
        return compensation.getFirst();
    }

    @Transactional(readOnly=true)
    public List<Alerta> alertas(JwtUser actor,Long branch) {
        existenciaService.autorizar(actor,branch,"inventario.consultar"); LocalDate today=existenciaService.hoy(); List<Alerta> out=new ArrayList<>();
        for(LoteInventario lote:lotes.findAllByIdSucursalAndFechaVencimientoBetweenAndCantidadRestanteGreaterThanOrderByFechaVencimientoAsc(
                branch,today,today.plusDays(30),BigDecimal.ZERO)) {
            productos.findByIdProductoAndIdSucursal(lote.getIdProducto(),branch).ifPresent(p->out.add(new Alerta("VENCIMIENTO",
                    p.getIdProducto(),p.getNombre(),lote.getCantidadRestante(),lote.getFechaVencimiento(),"Lote próximo a vencer")));
        }
        for(StockMinimoProducto minimum:minimos.findAllByIdSucursalOrderByIdProducto(branch)) {
            ProductoCatalogo p=existenciaService.insumo(branch,minimum.getIdProducto()); Saldo current=existenciaService.saldoInterno(branch,p.getIdProducto());
            if(current.disponible().compareTo(minimum.getCantidadMinima())<=0) out.add(new Alerta("STOCK_MINIMO",p.getIdProducto(),p.getNombre(),
                    current.disponible(),null,"Stock disponible igual o inferior al mínimo configurado"));
        }
        return List.copyOf(out);
    }

    @Transactional
    public Reserva reservar(JwtUser actor,Long branch,Long product,ReservaSolicitud request) {
        return reservaService.reservar(actor, branch, product, request);
    }

    @Transactional
    public Reserva liberarReserva(JwtUser actor,Long branch,Long idReserva) {
        return reservaService.liberarReserva(actor, branch, idReserva);
    }

    @Transactional
    public List<Movimiento> consumirReserva(JwtUser actor,Long branch,Long idReserva,String key) {
        return reservaService.consumirReserva(actor, branch, idReserva, key);
    }

    @Transactional
    public List<Movimiento> consumirReceta(JwtUser actor,Long branch,Long product,Long versionId,
            BigDecimal porciones,String referencia,String key) {
        return preparacionService.consumirReceta(actor, branch, product, versionId, porciones, referencia, key);
    }

    @Transactional
    public Conteo iniciarConteo(JwtUser actor,Long branch,ConteoSolicitud request) {
        return conteoService.iniciarConteo(actor, branch, request);
    }

    @Transactional
    public Conteo ingresarConteo(JwtUser actor,Long branch,Long countId,Long product,BigDecimal counted) {
        return conteoService.ingresarConteo(actor, branch, countId, product, counted);
    }

    @Transactional
    public Conteo confirmarConteo(JwtUser actor,Long branch,Long countId) {
        return conteoService.confirmarConteo(actor, branch, countId);
    }

    @Transactional
    public Conteo cancelarConteo(JwtUser actor,Long branch,Long countId) {
        return conteoService.cancelarConteo(actor, branch, countId);
    }

    @Transactional(readOnly=true)
    public List<Movimiento> movimientos(JwtUser actor,Long branch,Long product,int page,int size) {
        existenciaService.autorizar(actor,branch,"inventario.consultar"); existenciaService.insumo(branch,product);
        if(page<0||size<1||size>100) ExistenciaService.invalido("Paginación inválida");
        return movimientos.findAllByIdSucursalAndIdProductoOrderByFechaCreacionDesc(branch,product,PageRequest.of(page,size)).getContent().stream().map(existenciaService::dto).toList();
    }

    @Transactional
    public List<Movimiento> prepararPiezas(JwtUser actor, Long branch, Long product, OperacionSolicitud request) {
        return preparacionService.prepararPiezas(actor, branch, product, request);
    }

    String validarArticuloRecepcion(Long sucursal, Long producto, BigDecimal recibida,
            BigDecimal observada, boolean despiece) {
        return preparacionService.validarArticuloRecepcion(sucursal, producto, recibida, observada, despiece);
    }

    void bloquearArticulosRecepcion(Long sucursal, List<Long> articulos) {
        preparacionService.bloquearArticulosRecepcion(sucursal, articulos);
    }

    void prepararDesdeRecepcion(Long sucursal, Long producto, Long idLote, OperacionSolicitud solicitud) {
        preparacionService.prepararDesdeRecepcion(sucursal, producto, idLote, solicitud);
    }

    void autorizar(JwtUser actor,Long branch,String permission) {
        existenciaService.autorizar(actor, branch, permission);
    }
}
