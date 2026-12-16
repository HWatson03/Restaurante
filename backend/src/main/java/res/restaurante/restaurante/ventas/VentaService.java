package res.restaurante.restaurante.ventas;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.acceso.AccesoService;
import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.caja.entidad.MovimientoCaja;
import res.restaurante.restaurante.caja.entidad.SesionCaja;
import res.restaurante.restaurante.caja.repositorio.MovimientoCajaRepository;
import res.restaurante.restaurante.caja.repositorio.SesionCajaRepository;
import res.restaurante.restaurante.catalogo.CatalogoService;
import res.restaurante.restaurante.catalogo.entidad.ComponenteReceta;
import res.restaurante.restaurante.catalogo.entidad.PrecioVariante;
import res.restaurante.restaurante.catalogo.entidad.ProductoCatalogo;
import res.restaurante.restaurante.catalogo.entidad.RecetaVersion;
import res.restaurante.restaurante.catalogo.entidad.VarianteProducto;
import res.restaurante.restaurante.catalogo.entidad.UnidadMedida;
import res.restaurante.restaurante.catalogo.repositorio.ComponenteRecetaRepository;
import res.restaurante.restaurante.catalogo.repositorio.PrecioVarianteRepository;
import res.restaurante.restaurante.catalogo.repositorio.ProductoCatalogoRepository;
import res.restaurante.restaurante.catalogo.repositorio.RecetaVersionRepository;
import res.restaurante.restaurante.catalogo.repositorio.VarianteProductoRepository;
import res.restaurante.restaurante.catalogo.repositorio.UnidadMedidaRepository;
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
public class VentaService {
    private static final ZoneId ZONA_JORNADA=ZoneId.of("America/La_Paz");
    private static final long MINUTOS_RESERVA=10;
    private final AccesoService acceso;
    private final SucursalRepository sucursales;
    private final SesionCajaRepository sesiones;
    private final MovimientoCajaRepository movimientosCaja;
    private final CatalogoService catalogo;
    private final ProductoCatalogoRepository productos;
    private final VarianteProductoRepository variantes;
    private final PrecioVarianteRepository precios;
    private final RecetaVersionRepository recetas;
    private final ComponenteRecetaRepository componentes;
    private final UnidadMedidaRepository unidades;
    private final InventarioService inventario;
    private final ReservaInventarioRepository reservasInventario;
    private final PedidoBorradorRepository pedidos;
    private final PedidoLineaRepository lineas;
    private final PedidoReservaRepository reservasPedido;
    private final PedidoOperacionRepository operaciones;
    private final VentaRepository ventas;
    private final PagoVentaRepository pagos;
    private final ConsumoInternoRepository consumosInternos;
    private final MovimientoInventarioRepository movimientosInventario;
    private final DevolucionRepository devoluciones;
    private final DevolucionLineaRepository lineasDevolucion;

    public VentaService(AccesoService acceso,SucursalRepository sucursales,SesionCajaRepository sesiones,
            MovimientoCajaRepository movimientosCaja,CatalogoService catalogo,ProductoCatalogoRepository productos,
            VarianteProductoRepository variantes,PrecioVarianteRepository precios,RecetaVersionRepository recetas,
            ComponenteRecetaRepository componentes,UnidadMedidaRepository unidades,InventarioService inventario,ReservaInventarioRepository reservasInventario,
            PedidoBorradorRepository pedidos,PedidoLineaRepository lineas,PedidoReservaRepository reservasPedido,
            PedidoOperacionRepository operaciones,VentaRepository ventas,PagoVentaRepository pagos,
            ConsumoInternoRepository consumosInternos,MovimientoInventarioRepository movimientosInventario,
            DevolucionRepository devoluciones,DevolucionLineaRepository lineasDevolucion){
        this.acceso=acceso;this.sucursales=sucursales;this.sesiones=sesiones;this.movimientosCaja=movimientosCaja;
        this.catalogo=catalogo;this.productos=productos;this.variantes=variantes;this.precios=precios;this.recetas=recetas;
        this.componentes=componentes;this.unidades=unidades;this.inventario=inventario;this.reservasInventario=reservasInventario;
        this.pedidos=pedidos;this.lineas=lineas;this.reservasPedido=reservasPedido;this.operaciones=operaciones;
        this.ventas=ventas;this.pagos=pagos;this.consumosInternos=consumosInternos;this.movimientosInventario=movimientosInventario;
        this.devoluciones=devoluciones;this.lineasDevolucion=lineasDevolucion;
    }

    @Transactional
    public Pedido crear(JwtUser actor,Long branch,PedidoSolicitud request,String key){
        autorizar(actor,branch,"ventas.cobrar");if(request==null)invalido("Solicitud de pedido obligatoria");String k=clave(key);String channel=canal(request.canal());
        String requestHash=huella(channel+"|"+canonicalLines(request.lineas()));
        pedidos.bloquearIdempotencia(branch,k);
        var prior=pedidos.findByIdSucursalAndClaveIdempotencia(branch,k);
        if(prior.isPresent()){
            if(!prior.get().getHuellaCreacion().equals(requestHash))conflicto("Idempotency-Key usada con otros datos");
            if(!prior.get().getIdUsuario().equals(actor.userId()))prohibido();
            if(prior.get().getEstado().equals("BORRADOR")&&!prior.get().getFechaExpiracionReserva().isAfter(Instant.now())){
                sesionAbierta(actor,branch,prior.get().getIdSesionCaja());
                renovarReservasDePedido(actor,prior.get());
            }
            return dtoPedido(prior.get());
        }
        SesionCaja session=sesionAbierta(actor,branch,null);
        PedidoBorrador order=pedidos.saveAndFlush(new PedidoBorrador(branch,session.getIdSesionCaja(),actor.userId(),channel,k,
                requestHash,Instant.now().plusSeconds(MINUTOS_RESERVA*60)));
        List<LineaPreparada> prepared=prepararLineas(branch,channel,request.lineas(),List.of());
        reemplazarLineasYReservas(actor,order,prepared,1);
        BigDecimal total=prepared.stream().map(p->p.linea().getImporteTotal()).reduce(BigDecimal.ZERO,BigDecimal::add).setScale(2);
        order.actualizar(total,Instant.now().plusSeconds(MINUTOS_RESERVA*60));
        return dtoPedido(order);
    }

    @Transactional
    public Pedido editar(JwtUser actor,Long branch,Long orderId,PedidoSolicitud request,String key){
        autorizar(actor,branch,"ventas.cobrar");String k=clave(key);
        pedidos.bloquearOperacion(orderId,branch);
        PedidoBorrador order=pedidos.bloquear(orderId,branch).orElseThrow(()->noEncontrado("Borrador inexistente"));
        validarEditable(actor,branch,order);
        if(request==null)invalido("Solicitud de edición obligatoria");
        String fingerprint=huella(canonicalLines(request.lineas()));
        operaciones.bloquearIdempotencia(branch,k);
        var anyPrior=operaciones.findByIdSucursalAndClaveIdempotencia(branch,k);
        if(anyPrior.isPresent()&&!anyPrior.get().getIdPedido().equals(orderId))conflicto("Idempotency-Key ya usada en otro pedido");
        var prior=operaciones.findByIdSucursalAndClaveIdempotenciaAndIdPedido(branch,k,orderId);
        if(prior.isPresent()){
            if(!prior.get().getIdPedido().equals(orderId)||!prior.get().getHuellaContenido().equals(fingerprint))conflicto("Idempotency-Key usada con otros datos");
            return dtoPedido(order);
        }
        sesionAbierta(actor,branch,order.getIdSesionCaja());
        List<PedidoLinea> previous=lineas.findAllByIdPedidoOrderByIdPedidoLineaAsc(orderId);
        List<LineaPreparada> prepared=prepararLineas(branch,order.getCanal(),request.lineas(),previous);
        int revision=order.getRevisionBorrador()+1;
        reemplazarLineasYReservas(actor,order,prepared,revision);
        BigDecimal total=prepared.stream().map(p->p.linea().getImporteTotal()).reduce(BigDecimal.ZERO,BigDecimal::add).setScale(2);
        order.actualizar(total,Instant.now().plusSeconds(MINUTOS_RESERVA*60));
        operaciones.save(new PedidoOperacion(branch,orderId,k,fingerprint));
        return dtoPedido(order);
    }

    @Transactional
    public VentaDto.Venta cobrar(JwtUser actor,Long branch,Long orderId,CobroSolicitud request,String key){
        autorizar(actor,branch,"ventas.cobrar");String k=clave(key);
        if(request==null)invalido("Solicitud de cobro obligatoria");
        pedidos.bloquearOperacion(orderId,branch);
        List<PagoNormalizado> payments=normalizarPagos(request.pagos());
        String fingerprint=huella(orderId+"|"+payments.stream().map(p->p.metodo()+":"+p.monto().toPlainString()+":"+p.qrConfirmado()+":"+p.referencia()).reduce((a,b)->a+"|"+b).orElse(""));
        ventas.bloquearIdempotencia(branch,k);
        var repeated=ventas.findByIdSucursalAndClaveIdempotencia(branch,k);
        if(repeated.isPresent()){
            if(!repeated.get().getHuellaPago().equals(fingerprint))conflicto("Idempotency-Key usada con otros datos");
            return dtoVenta(repeated.get());
        }
        PedidoBorrador order=pedidos.bloquear(orderId,branch).orElseThrow(()->noEncontrado("Borrador inexistente"));
        validarEditable(actor,branch,order);
        if(!order.getFechaExpiracionReserva().isAfter(Instant.now()))conflicto("La reserva venció; modifica el borrador para revalidar existencias");
        if(!sesiones.findById(order.getIdSesionCaja()).map(SesionCaja::getEstado).orElse("").equals("ABIERTA"))conflicto("La caja del pedido está cerrada; el pedido no puede cobrarse");
        SesionCaja session=sesionAbierta(actor,branch,order.getIdSesionCaja());
        if(pedidos.findByIdPedidoAndIdSucursal(orderId,branch).orElseThrow().getEstado().equals("PAGADO"))conflicto("El borrador ya fue cobrado");
        BigDecimal totalPagado=payments.stream().map(PagoNormalizado::monto).reduce(BigDecimal.ZERO,BigDecimal::add).setScale(2);
        if(totalPagado.compareTo(order.getImporteTotal())!=0)invalido("La suma de pagos debe coincidir con el total calculado del pedido");
        List<PedidoLinea> orderLines=lineas.findAllByIdPedidoOrderByIdPedidoLineaAsc(orderId);
        if(orderLines.isEmpty())invalido("El borrador no contiene productos");
        for(PedidoLinea item:orderLines)catalogo.validarDisponibleParaVenta(branch,item.getIdProducto(),item.getIdVarianteProducto());
        Map<Long,BigDecimal> expectedReservations=new HashMap<>();
        Map<Long,BigDecimal> expectedConsumption=new HashMap<>();
        List<InventarioDto.Movimiento> saleInventoryMovements=new ArrayList<>();
        for(PedidoLinea item:orderLines){
            if(item.getIdRecetaVersion()==null){
                ProductoCatalogo product=productos.findByIdProductoAndIdSucursal(item.getIdProducto(),branch).orElseThrow();
                if(Set.of("INSUMO","PRODUCTO").contains(product.getTipo())&&product.getIdUnidadBase()!=null){
                    expectedReservations.merge(product.getIdProducto(),item.getCantidad(),BigDecimal::add);
                    expectedConsumption.merge(product.getIdProducto(),item.getCantidad(),BigDecimal::add);
                }
            }else for(ComponenteReceta component:componentes.findAllByIdRecetaVersionOrderByOrdenAsc(item.getIdRecetaVersion())){
                BigDecimal required=component.getCantidad().multiply(item.getCantidad()).stripTrailingZeros();
                expectedReservations.merge(component.getIdProductoInsumo(),required,BigDecimal::add);
                expectedConsumption.merge(component.getIdProductoInsumo(),required,BigDecimal::add);
            }
        }
        List<PedidoReserva> orderReservations=reservasPedido.findAllByIdPedidoOrderByIdProductoAsc(orderId);
        if(orderReservations.size()!=expectedReservations.size())conflicto("Las reservas del pedido no corresponden a sus líneas");
        for(PedidoReserva reserved:orderReservations){BigDecimal expected=expectedReservations.get(reserved.getIdProducto());
            if(expected==null||expected.compareTo(reserved.getCantidad())!=0)conflicto("Las reservas del pedido no corresponden a sus líneas");}
        for(PedidoReserva reserved:orderReservations){
            ReservaInventario reservation=reservasInventario.findByIdReservaInventarioAndIdSucursal(reserved.getIdReservaInventario(),branch)
                    .orElseThrow(()->conflictoReserva("Una reserva del pedido ya no existe"));
            if(!reservation.getEstado().equals("ACTIVA")||!reservation.getFechaExpiracion().isAfter(Instant.now()))
                conflicto("Una reserva venció; modifica el borrador para revalidar existencias");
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
                conflicto("El consumo de inventario no coincide con las líneas del pedido");
            saleInventoryMovements.addAll(consumed);
        }
        LocalDate businessDate=LocalDate.now(ZONA_JORNADA);pedidos.bloquearNumeroOrden(branch,businessDate);
        int orderNumber=pedidos.ultimaOrden(branch,businessDate)+1;
        res.restaurante.restaurante.ventas.entidad.Venta sale=ventas.saveAndFlush(new res.restaurante.restaurante.ventas.entidad.Venta(orderId,branch,session.getIdSesionCaja(),actor.userId(),businessDate,orderNumber,
                order.getImporteTotal(),k,fingerprint));
        for(InventarioDto.Movimiento movement:saleInventoryMovements)movimientosInventario.findById(movement.idMovimientoInventario()).ifPresent(m->m.asociarVenta(sale.getIdVenta()));
        for(PagoNormalizado payment:payments)pagos.save(new PagoVenta(sale.getIdVenta(),payment.metodo(),payment.monto(),payment.qrConfirmado(),payment.referencia()));
        BigDecimal cash=payments.stream().filter(p->p.metodo().equals("EFECTIVO")).map(PagoNormalizado::monto).reduce(BigDecimal.ZERO,BigDecimal::add);
        if(cash.signum()>0){
            movimientosCaja.saveAndFlush(new MovimientoCaja(session.getIdSesionCaja(),"VENTA",cash,
                    "Venta #"+orderNumber,"venta-"+sale.getIdVenta(),sale.getIdVenta()));
        }
        order.pagar();
        return dtoVenta(sale);
    }

    @Transactional(readOnly=true)
    public Pedido pedido(JwtUser actor,Long branch,Long orderId){
        autorizar(actor,branch,"ventas.consultar");return dtoPedido(pedidos.findByIdPedidoAndIdSucursal(orderId,branch).orElseThrow(()->noEncontrado("Pedido inexistente")));
    }
    @Transactional(readOnly=true)
    public VentaDto.Venta venta(JwtUser actor,Long branch,Long saleId){
        autorizar(actor,branch,"ventas.consultar");res.restaurante.restaurante.ventas.entidad.Venta sale=ventas.findById(saleId).filter(v->v.getIdSucursal().equals(branch)).orElseThrow(()->noEncontrado("Venta inexistente"));return dtoVenta(sale);
    }

    @Transactional
    public VentaDto.Devolucion devolver(JwtUser actor,Long branch,Long saleId,DevolucionSolicitud request,String key){
        autorizar(actor,branch,"ventas.devolver");if(request==null||request.lineas()==null||request.lineas().isEmpty()||request.lineas().size()>100)invalido("Indica entre 1 y 100 líneas de devolución");
        String idempotency=clave(key),reason=request.motivo()==null?"":request.motivo().trim();if(reason.isBlank()||reason.length()>240)invalido("Motivo obligatorio, máximo 240 caracteres");
        Set<String> unique=new HashSet<>();String canonical=request.lineas().stream().map(l->l==null?"null":l.idProducto()+":"+l.idVarianteProducto()+":"+(l.cantidad()==null?"null":l.cantidad().stripTrailingZeros().toPlainString())+":"+(l.condicion()==null?"null":l.condicion().trim().toUpperCase())).sorted().reduce((a,b)->a+";"+b).orElse("");
        String fingerprint=huella(reason+"|"+canonical);devoluciones.bloquearIdempotencia(branch,idempotency);
        var prior=devoluciones.findByIdSucursalAndClaveIdempotencia(branch,idempotency);
        if(prior.isPresent()){if(!prior.get().getHuellaContenido().equals(fingerprint))conflicto("Idempotency-Key usada con otros datos");return dtoDevolucion(prior.get());}
        var sale=ventas.bloquear(saleId,branch).orElseThrow(()->noEncontrado("Venta inexistente"));
        sesiones.bloquearOperacion(sale.getIdSesionCaja());SesionCaja session=sesiones.bloquearPorId(sale.getIdSesionCaja(),branch).orElseThrow(()->noEncontrado("La caja de la venta no existe"));
        if(!session.getEstado().equals("ABIERTA"))conflicto("La caja de la venta está cerrada; no se aceptan devoluciones de otro turno");
        if(!session.getIdResponsable().equals(actor.userId())&&!acceso.permisos(actor.userId(),branch).contains("caja.cerrar_ajena"))prohibido();
        PedidoBorrador order=pedidos.findById(sale.getIdPedido()).orElseThrow();List<PedidoLinea> sold=lineas.findAllByIdPedidoOrderByIdPedidoLineaAsc(order.getIdPedido());
        Map<String,PedidoLinea> byProduct=new HashMap<>();for(PedidoLinea line:sold)byProduct.put(line.getIdProducto()+":"+line.getIdVarianteProducto(),line);
        BigDecimal total=BigDecimal.ZERO;List<LineaDevolucionPreparada> prepared=new ArrayList<>();
        for(LineaDevolucionSolicitud item:request.lineas()){
            if(item==null||item.idProducto()==null||item.idVarianteProducto()==null||item.cantidad()==null||item.cantidad().signum()<=0||item.cantidad().scale()>6||item.cantidad().precision()>18)invalido("Producto, variante y cantidad válida obligatorios");
            String productKey=item.idProducto()+":"+item.idVarianteProducto();if(!unique.add(productKey))invalido("No repitas productos y variantes en líneas separadas");
            PedidoLinea original=byProduct.get(productKey);if(original==null)invalido("El producto no pertenece a esta venta");
            BigDecimal returned=devoluciones.cantidadDevuelta(saleId,original.getIdPedidoLinea());BigDecimal cumulativeQuantity=returned.add(item.cantidad());
            if(cumulativeQuantity.compareTo(original.getCantidad())>0)conflicto("La cantidad supera lo vendido menos las devoluciones anteriores");
            ProductoCatalogo product=productos.findByIdProductoAndIdSucursal(item.idProducto(),branch).orElseThrow();if(!product.isPermiteDevolucion())conflicto("El producto no admite devoluciones según su política");
            String condition=item.condicion()==null?"":item.condicion().trim().toUpperCase();if(!Set.of("CERRADO","ABIERTO","PREPARADO").contains(condition))invalido("Condición debe ser CERRADO, ABIERTO o PREPARADO");
            if(condition.equals("ABIERTO"))conflicto("No se aceptan devoluciones de productos abiertos");
            boolean restock=product.isPermiteReposicion()&&condition.equals("CERRADO");
            if(restock&&(!product.getTipo().equals("PRODUCTO")||product.getIdUnidadBase()==null||original.getIdRecetaVersion()!=null))
                conflicto("La reposición requiere un producto vendible directo, con unidad base y sin receta");
            BigDecimal amountBefore=devoluciones.importeDevueltoPorLinea(saleId,original.getIdPedidoLinea());
            BigDecimal cumulativeAmount=cumulativeQuantity.compareTo(original.getCantidad())==0?original.getImporteTotal():original.getImporteTotal()
                    .multiply(cumulativeQuantity).divide(original.getCantidad(),2,RoundingMode.HALF_UP);
            BigDecimal amount=cumulativeAmount.subtract(amountBefore).setScale(2);if(amount.signum()<=0)conflicto("La cantidad indicada no genera importe reembolsable");
            prepared.add(new LineaDevolucionPreparada(original,product,item.cantidad(),amount,condition,restock));total=total.add(amount);
        }
        total=total.setScale(2);
        if(devoluciones.importeDevuelto(saleId).add(total).compareTo(sale.getImporteTotal())>0)conflicto("El reembolso acumulado supera el importe pagado por esta venta");
        BigDecimal balance=session.getFondoInicial().add(movimientosCaja.balance(session.getIdSesionCaja()));if(balance.compareTo(total)<0)conflicto("Efectivo insuficiente en caja para el reembolso");
        res.restaurante.restaurante.ventas.entidad.Devolucion refund=devoluciones.saveAndFlush(new res.restaurante.restaurante.ventas.entidad.Devolucion(saleId,branch,session.getIdSesionCaja(),actor.userId(),total,reason,idempotency,fingerprint));
        for(LineaDevolucionPreparada item:prepared){
            res.restaurante.restaurante.ventas.entidad.DevolucionLinea refundLine=lineasDevolucion.saveAndFlush(new res.restaurante.restaurante.ventas.entidad.DevolucionLinea(refund.getIdDevolucion(),item.original().getIdPedidoLinea(),item.original().getIdProducto(),item.quantity(),item.amount(),item.condition(),item.restock()));
            if(item.restock())inventario.reponerProductoDevuelto(actor,branch,saleId,refund.getIdDevolucion(),refundLine.getIdDevolucionLinea(),item.original().getIdProducto(),item.quantity(),reason,"devolucion-"+refund.getIdDevolucion()+"-linea-"+refundLine.getIdDevolucionLinea());
        }
        lineasDevolucion.flush();MovimientoCaja cash=new MovimientoCaja(session.getIdSesionCaja(),"DEVOLUCION",total,"Devolución venta #"+sale.getNumeroOrden(),"devolucion-"+refund.getIdDevolucion());cash.vincularDevolucion(refund.getIdDevolucion());movimientosCaja.saveAndFlush(cash);
        return dtoDevolucion(refund);
    }

    @Transactional(readOnly=true)
    public VentaDto.Devolucion devolucion(JwtUser actor,Long branch,Long refundId){autorizar(actor,branch,"ventas.consultar");return dtoDevolucion(devoluciones.findById(refundId).filter(d->d.getIdSucursal().equals(branch)).orElseThrow(()->noEncontrado("Devolución inexistente")));}

    @Transactional
    public VentaDto.ConsumoInterno consumoInterno(JwtUser actor,Long branch,ConsumoSolicitud request,String key){
        autorizar(actor,branch,"ventas.cobrar");if(request==null)invalido("Solicitud de consumo obligatoria");
        String type=request.tipo()==null?"":request.tipo().trim().toUpperCase();
        if(!Set.of("PERSONAL","CORTESIA","INSUMO").contains(type))invalido("Tipo debe ser PERSONAL, CORTESIA o INSUMO");
        String beneficiary=textoOpcional(request.beneficiario(),120);if((!type.equals("INSUMO")&&(beneficiary==null||beneficiary.isBlank()))||(type.equals("INSUMO")&&beneficiary!=null))invalido("Beneficiario obligatorio solo para consumo de personal o cortesía");
        if(request.idProducto()==null||request.idProducto()<=0||request.cantidad()==null||request.cantidad().signum()<=0||request.cantidad().scale()>6||request.cantidad().precision()>18)invalido("Producto y cantidad válida obligatorios");
        String reason=request.motivo()==null?"":request.motivo().trim();if(reason.isBlank()||reason.length()>240)invalido("Motivo obligatorio, máximo 240 caracteres");
        String idempotency=clave(key);String fingerprint=huella(type+"|"+beneficiary+"|"+request.idProducto()+"|"+request.idVarianteProducto()+"|"+request.cantidad().stripTrailingZeros().toPlainString()+"|"+reason);
        consumosInternos.bloquearIdempotencia(branch,idempotency);
        var previous=consumosInternos.findByIdSucursalAndClaveIdempotencia(branch,idempotency);
        if(previous.isPresent()){if(!previous.get().getHuellaContenido().equals(fingerprint))conflicto("Idempotency-Key usada con otros datos");return dtoConsumo(previous.get());}
        SesionCaja session=sesionAbierta(actor,branch,null);ProductoCatalogo product=productos.findByIdProductoAndIdSucursal(request.idProducto(),branch)
                .filter(p->p.isActivo()&&!p.isArchivado()).orElseThrow(()->noEncontrado("Producto inexistente o inactivo"));
        Long recipeId=null;List<InventarioDto.Movimiento> stockMovements;
        String reference="Consumo interno "+type+" "+idempotency;
        if("INSUMO".equals(product.getTipo())){
            if(request.idVarianteProducto()!=null)invalido("Un insumo no admite variante");
            if(!Set.of("INSUMO","MERMA").contains(type))invalido("Un insumo solo admite consumo interno tipo INSUMO");
            stockMovements=inventario.registrarConsumoInterno(actor,branch,product.getIdProducto(),new InventarioDto.OperacionSolicitud(request.cantidad(),reference,reason,idempotency));
        }else{
            if(type.equals("INSUMO"))invalido("El tipo INSUMO requiere seleccionar un artículo de inventario");
            if(request.idVarianteProducto()==null)invalido("Variante obligatoria para productos de menú");
            VarianteProducto variant=variantes.findByIdVarianteProductoAndIdProducto(request.idVarianteProducto(),product.getIdProducto()).filter(VarianteProducto::isActiva).orElseThrow(()->noEncontrado("Variante inexistente o inactiva"));
            RecetaVersion recipe=recetas.findFirstByIdProductoAndIdVarianteProductoOrderByNumeroVersionDesc(product.getIdProducto(),variant.getIdVarianteProducto())
                    .or(()->recetas.findFirstByIdProductoAndIdVarianteProductoOrderByNumeroVersionDesc(product.getIdProducto(),null)).orElseThrow(()->noEncontrado("El producto no tiene una receta vigente"));
            recipeId=recipe.getIdRecetaVersion();
            stockMovements=inventario.consumirReceta(actor,branch,product.getIdProducto(),recipeId,request.cantidad(),reference,idempotency);
        }
        res.restaurante.restaurante.ventas.entidad.ConsumoInterno consumption=consumosInternos.saveAndFlush(new res.restaurante.restaurante.ventas.entidad.ConsumoInterno(branch,session.getIdSesionCaja(),actor.userId(),type,beneficiary,reason,
                product.getIdProducto(),request.idVarianteProducto(),recipeId,request.cantidad(),reference,idempotency,fingerprint));
        for(InventarioDto.Movimiento movement:stockMovements)movimientosInventario.findById(movement.idMovimientoInventario()).ifPresent(m->m.asociarConsumoInterno(consumption.getIdConsumoInterno()));
        return dtoConsumo(consumption);
    }

    @Transactional(readOnly=true)
    public VentaDto.ConsumoInterno consultarConsumo(JwtUser actor,Long branch,Long idConsumo){
        autorizar(actor,branch,"ventas.consultar");return dtoConsumo(consumosInternos.findByIdConsumoInternoAndIdSucursal(idConsumo,branch)
                .orElseThrow(()->noEncontrado("Consumo interno inexistente")));
    }

    private VentaDto.ConsumoInterno dtoConsumo(res.restaurante.restaurante.ventas.entidad.ConsumoInterno record){
        List<Long> ids=movimientosInventario.findIdsByIdConsumoInterno(record.getIdConsumoInterno());
        return new VentaDto.ConsumoInterno(record.getIdConsumoInterno(),record.getTipo(),record.getBeneficiario(),record.getMotivo(),record.getIdProducto(),
                record.getIdVarianteProducto(),record.getIdRecetaVersion(),record.getCantidad(),record.getFechaConsumo(),ids);
    }

    private VentaDto.Devolucion dtoDevolucion(res.restaurante.restaurante.ventas.entidad.Devolucion record){
        List<VentaDto.DevolucionLinea> items=lineasDevolucion.findAllByIdDevolucionOrderByIdDevolucionLineaAsc(record.getIdDevolucion()).stream().map(item->{
            PedidoLinea original=lineas.findById(item.getIdPedidoLinea()).orElseThrow();
            return new VentaDto.DevolucionLinea(item.getIdProducto(),original.getNombreProducto(),original.getNombreVariante(),item.getCantidad(),item.getImporte(),item.getCondicion(),item.isReponerStock());
        }).toList();
        return new VentaDto.Devolucion(record.getIdDevolucion(),record.getIdVenta(),record.getImporteTotal(),record.getMotivo(),record.getFechaDevolucion(),items);
    }

    private List<LineaPreparada> prepararLineas(Long branch,String channel,List<LineaSolicitud> requested,List<PedidoLinea> previous){
        if(requested==null||requested.isEmpty()||requested.size()>100)invalido("El pedido debe incluir entre 1 y 100 líneas");
        Map<String,PedidoLinea> old=new HashMap<>();for(PedidoLinea item:previous)old.put(item.getIdProducto()+":"+item.getIdVarianteProducto(),item);
        Set<String> unique=new HashSet<>();List<LineaPreparada> out=new ArrayList<>();
        for(LineaSolicitud item:requested){
            if(item==null||item.idProducto()==null||item.idVarianteProducto()==null||item.cantidad()==null||item.cantidad().signum()<=0||item.cantidad().scale()>6||item.cantidad().precision()>18)invalido("Producto, variante y cantidad positiva válidos son obligatorios");
            String key=item.idProducto()+":"+item.idVarianteProducto();if(!unique.add(key))invalido("No repitas productos y variantes en líneas separadas");
            catalogo.validarDisponibleParaVenta(branch,item.idProducto(),item.idVarianteProducto());
            ProductoCatalogo product=productos.findByIdProductoAndIdSucursal(item.idProducto(),branch).orElseThrow(()->noEncontrado("Producto inexistente"));
            if("INSUMO".equals(product.getTipo()))invalido("Los insumos no se venden como líneas de pedido");
            if(!product.isActivo()||product.isArchivado())invalido("Producto inactivo");
            VarianteProducto variant=variantes.findByIdVarianteProductoAndIdProducto(item.idVarianteProducto(),item.idProducto()).filter(VarianteProducto::isActiva).orElseThrow(()->noEncontrado("Variante inexistente o inactiva"));
            PedidoLinea prior=old.get(key);BigDecimal price;Long recipeId;
            if(prior!=null){price=prior.getPrecioUnitario();recipeId=prior.getIdRecetaVersion();}
            else{
                PrecioVariante priceRow=precios.findFirstByIdVarianteProductoAndCanalAndVigenteHastaIsNull(item.idVarianteProducto(),channel).orElseThrow(()->noEncontrado("El producto no tiene precio vigente para el canal"));
                price=priceRow.getImporte();
                RecetaVersion recipe=recetas.findFirstByIdProductoAndIdVarianteProductoOrderByNumeroVersionDesc(item.idProducto(),item.idVarianteProducto())
                        .or(()->recetas.findFirstByIdProductoAndIdVarianteProductoOrderByNumeroVersionDesc(item.idProducto(),null)).orElse(null);
                recipeId=recipe==null?null:recipe.getIdRecetaVersion();
            }
            if("PRODUCTO".equals(product.getTipo())&&recipeId==null&&product.getIdUnidadBase()==null)
                invalido("Un producto vendido directamente de inventario requiere unidad base para controlar existencias");
            BigDecimal amount=price.multiply(item.cantidad()).setScale(2,RoundingMode.HALF_UP);
            out.add(new LineaPreparada(item,new PedidoLinea(0L,product.getIdProducto(),variant.getIdVarianteProducto(),product.getNombre(),variant.getNombre(),item.cantidad(),price,amount,recipeId)));
        }
        return List.copyOf(out);
    }

    private void reemplazarLineasYReservas(JwtUser actor,PedidoBorrador order,List<LineaPreparada> prepared,int revision){
        for(PedidoReserva previous:reservasPedido.findAllByIdPedidoOrderByIdProductoAsc(order.getIdPedido()))
            try{inventario.liberarReserva(actor,order.getIdSucursal(),previous.getIdReservaInventario());}
            catch(ResponseStatusException failure){if(failure.getStatusCode()!=HttpStatus.NOT_FOUND)throw failure;}
        reservasPedido.deleteAllByIdPedido(order.getIdPedido());reservasPedido.flush();
        lineas.deleteAllByIdPedido(order.getIdPedido());lineas.flush();
        BigDecimal total=BigDecimal.ZERO;
        for(LineaPreparada row:prepared){PedidoLinea line=row.linea();PedidoLinea saved=lineas.save(new PedidoLinea(order.getIdPedido(),line.getIdProducto(),line.getIdVarianteProducto(),line.getNombreProducto(),line.getNombreVariante(),line.getCantidad(),line.getPrecioUnitario(),line.getImporteTotal(),line.getIdRecetaVersion()));total=total.add(saved.getImporteTotal());}
        Map<Long,BigDecimal> requirements=new HashMap<>();
        for(LineaPreparada row:prepared){Long recipeId=row.linea().getIdRecetaVersion();
            if(recipeId==null){
                ProductoCatalogo item=productos.findByIdProductoAndIdSucursal(row.linea().getIdProducto(),order.getIdSucursal()).orElseThrow();
                if(Set.of("INSUMO","PRODUCTO").contains(item.getTipo())&&item.getIdUnidadBase()!=null)requirements.merge(item.getIdProducto(),row.request().cantidad(),BigDecimal::add);
                continue;
            }
            for(ComponenteReceta component:componentes.findAllByIdRecetaVersionOrderByOrdenAsc(recipeId)){
                BigDecimal need=component.getCantidad().multiply(row.request().cantidad()).stripTrailingZeros();
                if(need.scale()>6||need.precision()>18)invalido("El consumo calculado supera la precisión admitida del inventario");
                requirements.merge(component.getIdProductoInsumo(),need,BigDecimal::add);
            }
        }
        for(var requirement:requirements.entrySet()){
            ProductoCatalogo ingredient=productos.findByIdProductoAndIdSucursal(requirement.getKey(),order.getIdSucursal()).orElseThrow();
            if(ingredient.getIdUnidadBase()==null)invalido("El insumo reservado no tiene unidad base");
            int scale=unidades.findById(ingredient.getIdUnidadBase()).map(UnidadMedida::getEscala).orElseThrow(()->noEncontrado("Unidad base del insumo inexistente"));
            if(requirement.getValue().stripTrailingZeros().scale()>scale)invalido("La cantidad calculada supera la precisión de la unidad base del insumo");
        }
        for(var need:requirements.entrySet()){
            String reservationKey="pedido-"+order.getIdPedido()+"-r"+revision+"-"+need.getKey();
            InventarioDto.Reserva reserved=inventario.reservar(actor,order.getIdSucursal(),need.getKey(),
                    new InventarioDto.ReservaSolicitud(need.getValue(),"Pedido #"+order.getIdPedido(),reservationKey));
            reservasPedido.save(new PedidoReserva(order.getIdPedido(),need.getKey(),reserved.idReservaInventario(),need.getValue(),revision));
        }
        reservasPedido.flush();
    }

    private void renovarReservasDePedido(JwtUser actor,PedidoBorrador order){
        if(!order.getEstado().equals("BORRADOR"))return;
        List<PedidoLinea> saved=lineas.findAllByIdPedidoOrderByIdPedidoLineaAsc(order.getIdPedido());
        List<LineaPreparada> prepared=saved.stream().map(line->new LineaPreparada(
                new LineaSolicitud(line.getIdProducto(),line.getIdVarianteProducto(),line.getCantidad()),line)).toList();
        reemplazarLineasYReservas(actor,order,prepared,order.getRevisionBorrador()+1);
        order.renovarReservas(Instant.now().plusSeconds(MINUTOS_RESERVA*60));
    }

    private Pedido dtoPedido(PedidoBorrador order){
        List<Linea> items=lineas.findAllByIdPedidoOrderByIdPedidoLineaAsc(order.getIdPedido()).stream().map(l->new Linea(l.getIdProducto(),l.getIdVarianteProducto(),l.getNombreProducto(),l.getNombreVariante(),l.getCantidad(),l.getPrecioUnitario(),l.getImporteTotal(),l.getIdRecetaVersion())).toList();
        List<Reserva> reserved=reservasPedido.findAllByIdPedidoOrderByIdProductoAsc(order.getIdPedido()).stream().map(r->{
            ReservaInventario current=reservasInventario.findById(r.getIdReservaInventario()).orElseThrow();return new Reserva(r.getIdProducto(),r.getCantidad(),current.getFechaExpiracion());}).toList();
        return new Pedido(order.getIdPedido(),order.getEstado(),order.getCanal(),order.getImporteTotal(),order.getFechaExpiracionReserva(),items,reserved);
    }
    private VentaDto.Venta dtoVenta(res.restaurante.restaurante.ventas.entidad.Venta sale){
        PedidoBorrador order=pedidos.findById(sale.getIdPedido()).orElseThrow();
        List<Linea> items=lineas.findAllByIdPedidoOrderByIdPedidoLineaAsc(order.getIdPedido()).stream().map(l->new Linea(l.getIdProducto(),l.getIdVarianteProducto(),l.getNombreProducto(),l.getNombreVariante(),l.getCantidad(),l.getPrecioUnitario(),l.getImporteTotal(),l.getIdRecetaVersion())).toList();
        List<Pago> tender=pagos.findAllByIdVentaOrderByIdPagoVentaAsc(sale.getIdVenta()).stream().map(p->new Pago(p.getMetodo(),p.getMonto(),p.isQrConfirmado(),p.getReferencia())).toList();
        return new VentaDto.Venta(sale.getIdVenta(),sale.getIdPedido(),sale.getFechaOperativa(),sale.getNumeroOrden(),sale.getImporteTotal(),sale.getFechaCobro(),items,tender);
    }
    private void validarEditable(JwtUser actor,Long branch,PedidoBorrador order){
        if(!order.getIdUsuario().equals(actor.userId()))prohibido();
        if(!order.getEstado().equals("BORRADOR"))conflicto("El pedido ya no se puede editar ni cobrar");
    }
    private SesionCaja sesionAbierta(JwtUser actor,Long branch,Long expected){
        SesionCaja session;
        if(expected==null){SesionCaja found=sesiones.findFirstByIdSucursalAndEstado(branch,"ABIERTA").orElseThrow(()->conflictoCaja("No hay caja abierta en la sucursal"));
            sesiones.bloquearOperacion(found.getIdSesionCaja());session=sesiones.bloquearPorId(found.getIdSesionCaja(),branch).orElseThrow(()->noEncontrado("La caja vinculada al pedido no existe"));}
        else{sesiones.bloquearOperacion(expected);session=sesiones.bloquearPorId(expected,branch).orElseThrow(()->noEncontrado("La caja vinculada al pedido no existe"));}
        if(!session.getEstado().equals("ABIERTA"))conflicto("La caja vinculada al pedido está cerrada");
        if(!session.getIdResponsable().equals(actor.userId())&&!acceso.permisos(actor.userId(),branch).contains("caja.cerrar_ajena"))prohibido();
        return session;
    }
    private void autorizar(JwtUser actor,Long branch,String permission){
        if(branch==null||branch<=0)invalido("Sucursal inválida");sucursales.findByIdSucursalAndActivaTrue(branch).orElseThrow(()->noEncontrado("Sucursal inexistente o inactiva"));
        if(!acceso.permisos(actor.userId(),branch).contains(permission))prohibido();
    }
    private List<PagoNormalizado> normalizarPagos(List<PagoSolicitud> values){
        if(values==null||values.isEmpty()||values.size()>2)invalido("Indica uno o dos métodos de pago");List<PagoNormalizado> out=new ArrayList<>();Set<String> methods=new HashSet<>();
        for(PagoSolicitud payment:values){if(payment==null||payment.monto()==null||payment.monto().signum()<=0||payment.monto().scale()>2||payment.monto().precision()>18)invalido("El monto de cada pago debe ser positivo y tener hasta dos decimales");
            String method=payment.metodo()==null?"":payment.metodo().trim().toUpperCase();if(!Set.of("EFECTIVO","QR").contains(method)||!methods.add(method))invalido("Método de pago inválido o repetido");
            boolean confirmed=Boolean.TRUE.equals(payment.qrConfirmado());if(method.equals("QR")&&!confirmed)invalido("El QR debe confirmarse manualmente antes del cobro");
            out.add(new PagoNormalizado(method,payment.monto().setScale(2),confirmed,textoOpcional(payment.referencia(),160)));
        }
        return out.stream().sorted(Comparator.comparing(PagoNormalizado::metodo)).toList();
    }
    private String canonicalLines(List<LineaSolicitud> lines){if(lines==null)return "";return lines.stream().map(l->l==null?"null":String.valueOf(l.idProducto())+":"+l.idVarianteProducto()+":"+(l.cantidad()==null?"null":l.cantidad().stripTrailingZeros().toPlainString())).reduce((a,b)->a+";"+b).orElse("");}
    private String canal(String value){String channel=value==null?"":value.trim().toUpperCase();if(!Set.of("SALON","DELIVERY").contains(channel))invalido("Canal debe ser SALON o DELIVERY");return channel;}
    private String clave(String value){if(value==null||value.isBlank()||value.trim().length()>res.restaurante.restaurante.config.api.IdempotenciaApi.MAX_LONGITUD)invalido("Idempotency-Key inválida");return value.trim();}
    private String textoOpcional(String value,int max){if(value==null||value.isBlank())return null;if(value.trim().length()>max)invalido("Referencia demasiado larga");return value.trim();}
    private String huella(String value){try{byte[] hash=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));return java.util.HexFormat.of().formatHex(hash);}catch(Exception e){throw new IllegalStateException(e);}}
    private void prohibido(){throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Permiso insuficiente");}
    private void invalido(String message){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
    private void conflicto(String message){throw new ResponseStatusException(HttpStatus.CONFLICT,message);}
    private ResponseStatusException conflictoCaja(String message){return new ResponseStatusException(HttpStatus.CONFLICT,message);}
    private ResponseStatusException conflictoReserva(String message){return new ResponseStatusException(HttpStatus.CONFLICT,message);}
    private ResponseStatusException noEncontrado(String message){return new ResponseStatusException(HttpStatus.NOT_FOUND,message);}
    private record LineaPreparada(LineaSolicitud request,PedidoLinea linea){}
    private record LineaDevolucionPreparada(PedidoLinea original,ProductoCatalogo product,BigDecimal quantity,BigDecimal amount,String condition,boolean restock){}
    private record PagoNormalizado(String metodo,BigDecimal monto,boolean qrConfirmado,String referencia){}
}
