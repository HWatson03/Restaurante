package res.restaurante.restaurante.ventas;

import java.math.BigDecimal;
import res.restaurante.restaurante.cocina.CocinaService;
import res.restaurante.restaurante.cocina.CocinaDto.Pieza;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import res.restaurante.restaurante.caja.entidad.MovimientoCaja;
import res.restaurante.restaurante.caja.entidad.SesionCaja;
import res.restaurante.restaurante.caja.repositorio.MovimientoCajaRepository;
import res.restaurante.restaurante.caja.repositorio.SesionCajaRepository;
import res.restaurante.restaurante.catalogo.CatalogoService;
import res.restaurante.restaurante.catalogo.entidad.ComponenteReceta;
import res.restaurante.restaurante.catalogo.entidad.ProductoCatalogo;
import res.restaurante.restaurante.catalogo.repositorio.ComponenteRecetaRepository;
import res.restaurante.restaurante.catalogo.repositorio.ProductoCatalogoRepository;
import res.restaurante.restaurante.config.security.JwtUser;
import res.restaurante.restaurante.inventario.InventarioDto;
import res.restaurante.restaurante.inventario.InventarioService;
import res.restaurante.restaurante.inventario.entidad.ReservaInventario;
import res.restaurante.restaurante.inventario.repositorio.ReservaInventarioRepository;
import res.restaurante.restaurante.inventario.repositorio.MovimientoInventarioRepository;
import res.restaurante.restaurante.ventas.entidad.*;
import res.restaurante.restaurante.ventas.repositorio.*;
import static res.restaurante.restaurante.ventas.VentaDto.*;

@Service
@RequiredArgsConstructor
public class VentaService {
    private final SesionCajaRepository sesiones;
    private final MovimientoCajaRepository movimientosCaja;
    private final CatalogoService catalogo;
    private final ProductoCatalogoRepository productos;
    private final ComponenteRecetaRepository componentes;
    private final InventarioService inventario;
    private final ReservaInventarioRepository reservasInventario;
    private final PedidoBorradorRepository pedidos;
    private final PedidoLineaRepository lineas;
    private final PedidoReservaRepository reservasPedido;
    private final VentaRepository ventas;
    private final CocinaService cocina;
    private final PagoVentaRepository pagos;
    private final MovimientoInventarioRepository movimientosInventario;
    private final ConsumoInternoService consumoInternoService;
    private final CorreccionPagoService correccionPagoService;
    private final DevolucionService devolucionService;
    private final OperacionVentaService operacionVentaService;
    private final PagoVentaService pagoVentaService;
    private final PedidoService pedidoService;

    private static final ZoneId ZONA_JORNADA=ZoneId.of("America/La_Paz");

    @Transactional
    public Pedido crear(JwtUser actor,Long branch,PedidoSolicitud request,String key) {
        return pedidoService.crear(actor, branch, request, key);
    }

    @Transactional
    public Pedido editar(JwtUser actor,Long branch,Long orderId,PedidoSolicitud request,String key) {
        return pedidoService.editar(actor, branch, orderId, request, key);
    }

    @Transactional
    public VentaDto.Venta cobrar(JwtUser actor,Long branch,Long orderId,CobroSolicitud request,String key){
        operacionVentaService.autorizar(actor,branch,"ventas.cobrar");String k=operacionVentaService.clave(key);
        if(request==null)operacionVentaService.invalido("Solicitud de cobro obligatoria");
        pedidos.bloquearOperacion(orderId,branch);
        List<PagoVentaService.PagoNormalizado> payments=pagoVentaService.normalizarPagos(request.pagos());
        BigDecimal cash=payments.stream().filter(p->p.metodo().equals("EFECTIVO")).map(PagoVentaService.PagoNormalizado::monto).reduce(BigDecimal.ZERO,BigDecimal::add);
        BigDecimal recibido=pagoVentaService.validarRecibido(request.efectivoRecibido(),cash);
        String nombre=CocinaService.texto(request.nombreReferencia(),60);
        String despacho=nombre.isEmpty() && !request.paraLlevar() && request.idDespacho()==null && !request.tamanoConfirmado()
                ? "" : operacionVentaService.huella(nombre+"|"+request.paraLlevar()+"|"+request.idDespacho()+"|"+request.tamanoConfirmado())+"|";
        String fingerprint=operacionVentaService.huella(despacho+(request.efectivoRecibido()==null?"":"recibido="+recibido+"|")+orderId+"|"+payments.stream().map(p->p.metodo()+":"+p.monto().toPlainString()+":"+p.qrConfirmado()+":"+p.referencia()).reduce((a,b)->a+"|"+b).orElse(""));
        ventas.bloquearIdempotencia(branch,k);
        var repeated=ventas.findByIdSucursalAndClaveIdempotencia(branch,k);
        if(repeated.isPresent()){
            if(!repeated.get().getHuellaPago().equals(fingerprint))operacionVentaService.conflicto("Idempotency-Key usada con otros datos");
            return pagoVentaService.dtoVenta(repeated.get());
        }
        PedidoBorrador order=pedidos.bloquear(orderId,branch).orElseThrow(()->operacionVentaService.noEncontrado("Borrador inexistente"));
        pedidoService.validarEditable(actor,branch,order);
        if(!order.getFechaExpiracionReserva().isAfter(Instant.now()))operacionVentaService.conflicto("La reserva venció; modifica el borrador para revalidar existencias");
        if(!sesiones.findById(order.getIdSesionCaja()).map(SesionCaja::getEstado).orElse("").equals("ABIERTA"))operacionVentaService.conflicto("La caja del pedido está cerrada; el pedido no puede cobrarse");
        SesionCaja session=operacionVentaService.sesionAbierta(actor,branch,order.getIdSesionCaja());
        if(pedidos.findByIdPedidoAndIdSucursal(orderId,branch).orElseThrow().getEstado().equals("PAGADO"))operacionVentaService.conflicto("El borrador ya fue cobrado");
        BigDecimal totalPagado=payments.stream().map(PagoVentaService.PagoNormalizado::monto).reduce(BigDecimal.ZERO,BigDecimal::add).setScale(2);
        if(totalPagado.compareTo(order.getImporteTotal())!=0)operacionVentaService.invalido("La suma de pagos debe coincidir con el total calculado del pedido");
        List<PedidoLinea> orderLines=lineas.findAllByIdPedidoOrderByIdPedidoLineaAsc(orderId);
        if(orderLines.isEmpty())operacionVentaService.invalido("El borrador no contiene productos");
        for(PedidoLinea item:orderLines)catalogo.validarDisponibleParaVenta(branch,item.getIdProducto(),item.getIdVarianteProducto());
        Map<Long,BigDecimal> expectedReservations=new HashMap<>();
        Map<Long,BigDecimal> expectedConsumption=new HashMap<>();
        List<InventarioDto.Movimiento> saleInventoryMovements=new ArrayList<>();
        List<Pieza> piezas=new ArrayList<>();
        for(PedidoLinea item:orderLines){
            var composicion=cocina.componentes(branch,item.getIdVarianteProducto());
            for(Pieza p:composicion)piezas.add(new Pieza(p.idProducto(),p.tamano(),p.cantidad().multiply(item.getCantidad()),item.getIdPedidoLinea()));
            if(item.getIdRecetaVersion()==null){
                if(!composicion.isEmpty())continue;
                ProductoCatalogo product=productos.findByIdProductoAndIdSucursal(item.getIdProducto(),branch).orElseThrow();
                if(Set.of("INSUMO","PRODUCTO").contains(product.getTipo())&&product.getIdUnidadBase()!=null){
                    expectedReservations.merge(product.getIdProducto(),item.getCantidad(),BigDecimal::add);
                    expectedConsumption.merge(product.getIdProducto(),item.getCantidad(),BigDecimal::add);
                }
            }else for(ComponenteReceta component:componentes.findAllByIdRecetaVersionOrderByOrdenAsc(item.getIdRecetaVersion())){
                if(composicion.stream().anyMatch(p->p.idProducto().equals(component.getIdProductoInsumo())))continue;
                BigDecimal required=component.getCantidad().multiply(item.getCantidad()).stripTrailingZeros();
                expectedReservations.merge(component.getIdProductoInsumo(),required,BigDecimal::add);
                expectedConsumption.merge(component.getIdProductoInsumo(),required,BigDecimal::add);
            }
        }
        List<PedidoReserva> orderReservations=reservasPedido.findAllByIdPedidoOrderByIdProductoAsc(orderId);
        if(orderReservations.size()!=expectedReservations.size())operacionVentaService.conflicto("Las reservas del pedido no corresponden a sus líneas");
        for(PedidoReserva reserved:orderReservations){BigDecimal expected=expectedReservations.get(reserved.getIdProducto());
            if(expected==null||expected.compareTo(reserved.getCantidad())!=0)operacionVentaService.conflicto("Las reservas del pedido no corresponden a sus líneas");}
        for(PedidoReserva reserved:orderReservations){
            ReservaInventario reservation=reservasInventario.findByIdReservaInventarioAndIdSucursal(reserved.getIdReservaInventario(),branch)
                    .orElseThrow(()->operacionVentaService.conflictoReserva("Una reserva del pedido ya no existe"));
            if(!reservation.getEstado().equals("ACTIVA")||!reservation.getFechaExpiracion().isAfter(Instant.now()))
                operacionVentaService.conflicto("Una reserva venció; modifica el borrador para revalidar existencias");
        }
        if(!expectedConsumption.isEmpty()){
            List<InventarioDto.Movimiento> consumed=new ArrayList<>();
            for(PedidoReserva reserved:orderReservations)
                consumed.addAll(inventario.consumirReserva(actor,branch,reserved.getIdReservaInventario(),
                        "venta-consumo-"+orderId+"-"+reserved.getIdProducto()));
            Map<Long,BigDecimal> actualConsumption=new HashMap<>();
            for(InventarioDto.Movimiento movement:consumed)actualConsumption.merge(movement.idProducto(),movement.cantidad(),BigDecimal::add);
            if(actualConsumption.size()!=expectedConsumption.size()||expectedConsumption.entrySet().stream()
                    .anyMatch(entry->actualConsumption.get(entry.getKey())==null||actualConsumption.get(entry.getKey()).compareTo(entry.getValue())!=0))
                operacionVentaService.conflicto("El consumo de inventario no coincide con las líneas del pedido");
            saleInventoryMovements.addAll(consumed);
        }
        LocalDate businessDate=LocalDate.now(ZONA_JORNADA);pedidos.bloquearNumeroOrden(branch,businessDate);
        int orderNumber=pedidos.ultimaOrden(branch,businessDate)+1;
        res.restaurante.restaurante.ventas.entidad.Venta sale=ventas.saveAndFlush(new res.restaurante.restaurante.ventas.entidad.Venta(orderId,branch,session.getIdSesionCaja(),actor.userId(),businessDate,orderNumber,
                order.getImporteTotal(),k,fingerprint,recibido));
        sale.identificar(nombre,request.paraLlevar());
        cocina.despachar(actor,branch,session.getIdSesionCaja(),sale.getIdVenta(),null,nombre,order.getCanal(),
                request.paraLlevar(),piezas,request.idDespacho(),request.tamanoConfirmado());
        for(InventarioDto.Movimiento movement:saleInventoryMovements)movimientosInventario.findById(movement.idMovimientoInventario()).ifPresent(m->m.asociarVenta(sale.getIdVenta()));
        for(PagoVentaService.PagoNormalizado payment:payments)pagos.save(new PagoVenta(sale.getIdVenta(),payment.metodo(),payment.monto(),payment.qrConfirmado(),payment.referencia()));
        if(cash.signum()>0){
            movimientosCaja.saveAndFlush(new MovimientoCaja(session.getIdSesionCaja(),"VENTA",cash,
                    "Venta #"+orderNumber,"venta-"+sale.getIdVenta(),sale.getIdVenta()));
        }
        order.pagar();
        return pagoVentaService.dtoVenta(sale);
    }

    @Transactional(readOnly=true)
    public Pedido pedido(JwtUser actor,Long branch,Long orderId) {
        return pedidoService.pedido(actor, branch, orderId);
    }

    @Transactional(readOnly=true)
    public VentaDto.Venta venta(JwtUser actor,Long branch,Long saleId){
        operacionVentaService.autorizar(actor,branch,"ventas.consultar");res.restaurante.restaurante.ventas.entidad.Venta sale=ventas.findById(saleId).filter(v->v.getIdSucursal().equals(branch)).orElseThrow(()->operacionVentaService.noEncontrado("Venta inexistente"));return pagoVentaService.dtoVenta(sale);
    }

    @Transactional
    public VentaDto.Devolucion devolver(JwtUser actor,Long branch,Long saleId,DevolucionSolicitud request,String key) {
        return devolucionService.devolver(actor, branch, saleId, request, key);
    }

    @Transactional(readOnly=true)
    public VentaDto.Devolucion devolucion(JwtUser actor,Long branch,Long refundId) {
        return devolucionService.devolucion(actor, branch, refundId);
    }

    @Transactional
    public VentaDto.ConsumoInterno consumoInterno(JwtUser actor,Long branch,ConsumoSolicitud request,String key) {
        return consumoInternoService.consumoInterno(actor, branch, request, key);
    }

    @Transactional
    public List<VentaDto.ConsumoInterno> consumoPedido(JwtUser actor,Long branch,List<ConsumoSolicitud> solicitudes,String key) {
        return consumoInternoService.consumoPedido(actor, branch, solicitudes, key);
    }

    @Transactional(readOnly=true)
    public VentaDto.ConsumoInterno consultarConsumo(JwtUser actor,Long branch,Long idConsumo) {
        return consumoInternoService.consultarConsumo(actor, branch, idConsumo);
    }

    @Transactional(readOnly=true)
    public List<VentaTurno> turno(JwtUser actor,Long branch){
        operacionVentaService.autorizar(actor,branch,"ventas.consultar");
        return sesiones.findFirstByIdSucursalAndEstado(branch,"ABIERTA")
                .map(s->ventas.findByIdSucursalAndIdSesionCajaOrderByFechaCobroDesc(branch,s.getIdSesionCaja())
                        .stream().map(v->new VentaTurno(v.getIdVenta(),v.getNumeroOrden(),v.getFechaCobro(),v.getImporteTotal())).toList())
                .orElseGet(List::of);
    }

    @Transactional
    public VentaDto.Venta corregirPago(JwtUser actor,Long branch,Long saleId,CorreccionSolicitud request,String key) {
        return correccionPagoService.corregirPago(actor, branch, saleId, request, key);
    }
}
