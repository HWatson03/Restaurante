package res.restaurante.restaurante.ventas;

import java.math.BigDecimal;
import res.restaurante.restaurante.cocina.CocinaService;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import res.restaurante.restaurante.acceso.AccesoService;
import res.restaurante.restaurante.caja.entidad.MovimientoCaja;
import res.restaurante.restaurante.caja.entidad.SesionCaja;
import res.restaurante.restaurante.caja.repositorio.MovimientoCajaRepository;
import res.restaurante.restaurante.caja.repositorio.SesionCajaRepository;
import res.restaurante.restaurante.catalogo.entidad.ProductoCatalogo;
import res.restaurante.restaurante.catalogo.repositorio.ProductoCatalogoRepository;
import res.restaurante.restaurante.config.security.JwtUser;
import res.restaurante.restaurante.inventario.InventarioService;
import res.restaurante.restaurante.ventas.entidad.*;
import res.restaurante.restaurante.ventas.repositorio.*;
import static res.restaurante.restaurante.ventas.VentaDto.*;

@Service
@RequiredArgsConstructor
class DevolucionService {
    private final AccesoService acceso;
    private final SesionCajaRepository sesiones;
    private final MovimientoCajaRepository movimientosCaja;
    private final ProductoCatalogoRepository productos;
    private final InventarioService inventario;
    private final PedidoBorradorRepository pedidos;
    private final PedidoLineaRepository lineas;
    private final VentaRepository ventas;
    private final CocinaService cocina;
    private final DevolucionRepository devoluciones;
    private final DevolucionLineaRepository lineasDevolucion;
    private final OperacionVentaService operacionVentaService;

    VentaDto.Devolucion devolver(JwtUser actor,Long branch,Long saleId,DevolucionSolicitud request,String key){
        operacionVentaService.autorizar(actor,branch,"ventas.devolver");if(request==null||request.lineas()==null||request.lineas().isEmpty()||request.lineas().size()>100)operacionVentaService.invalido("Indica entre 1 y 100 líneas de devolución");
        String idempotency=operacionVentaService.clave(key),reason=request.motivo()==null?"":request.motivo().trim();if(reason.isBlank()||reason.length()>240)operacionVentaService.invalido("Motivo obligatorio, máximo 240 caracteres");
        Set<String> unique=new HashSet<>();String canonical=request.lineas().stream().map(l->l==null?"null":l.idProducto()+":"+l.idVarianteProducto()+":"+(l.cantidad()==null?"null":l.cantidad().stripTrailingZeros().toPlainString())+":"+(l.condicion()==null?"null":l.condicion().trim().toUpperCase())).sorted().reduce((a,b)->a+";"+b).orElse("");
        String fingerprint=operacionVentaService.huella(reason+"|"+canonical);devoluciones.bloquearIdempotencia(branch,idempotency);
        var prior=devoluciones.findByIdSucursalAndClaveIdempotencia(branch,idempotency);
        if(prior.isPresent()){if(!prior.get().getHuellaContenido().equals(fingerprint))operacionVentaService.conflicto("Idempotency-Key usada con otros datos");return dtoDevolucion(prior.get());}
        var sale=ventas.bloquear(saleId,branch).orElseThrow(()->operacionVentaService.noEncontrado("Venta inexistente"));
        sesiones.bloquearOperacion(sale.getIdSesionCaja());SesionCaja session=sesiones.bloquearPorId(sale.getIdSesionCaja(),branch).orElseThrow(()->operacionVentaService.noEncontrado("La caja de la venta no existe"));
        if(!session.getEstado().equals("ABIERTA"))operacionVentaService.conflicto("La caja de la venta está cerrada; no se aceptan devoluciones de otro turno");
        if(!session.getIdResponsable().equals(actor.userId())&&!acceso.permisos(actor.userId(),branch).contains("caja.cerrar_ajena"))operacionVentaService.prohibido();
        PedidoBorrador order=pedidos.findById(sale.getIdPedido()).orElseThrow();List<PedidoLinea> sold=lineas.findAllByIdPedidoOrderByIdPedidoLineaAsc(order.getIdPedido());
        Map<String,PedidoLinea> byProduct=new HashMap<>();for(PedidoLinea line:sold)byProduct.put(line.getIdProducto()+":"+line.getIdVarianteProducto(),line);
        BigDecimal total=BigDecimal.ZERO;List<LineaDevolucionPreparada> prepared=new ArrayList<>();
        for(LineaDevolucionSolicitud item:request.lineas()){
            if(item==null||item.idProducto()==null||item.idVarianteProducto()==null||item.cantidad()==null||item.cantidad().signum()<=0||item.cantidad().scale()>6||item.cantidad().precision()>18)operacionVentaService.invalido("Producto, variante y cantidad válida obligatorios");
            String productKey=item.idProducto()+":"+item.idVarianteProducto();if(!unique.add(productKey))operacionVentaService.invalido("No repitas productos y variantes en líneas separadas");
            PedidoLinea original=byProduct.get(productKey);if(original==null)operacionVentaService.invalido("El producto no pertenece a esta venta");
            BigDecimal returned=devoluciones.cantidadDevuelta(saleId,original.getIdPedidoLinea());BigDecimal cumulativeQuantity=returned.add(item.cantidad());
            if(cumulativeQuantity.compareTo(original.getCantidad())>0)operacionVentaService.conflicto("La cantidad supera lo vendido menos las devoluciones anteriores");
            ProductoCatalogo product=productos.findByIdProductoAndIdSucursal(item.idProducto(),branch).orElseThrow();if(!product.isPermiteDevolucion())operacionVentaService.conflicto("El producto no admite devoluciones según su política");
            String condition=item.condicion()==null?"":item.condicion().trim().toUpperCase();if(!Set.of("CERRADO","ABIERTO","PREPARADO").contains(condition))operacionVentaService.invalido("Condición debe ser CERRADO, ABIERTO o PREPARADO");
            if(condition.equals("ABIERTO"))operacionVentaService.conflicto("No se aceptan devoluciones de productos abiertos");
            boolean restock=product.isPermiteReposicion()&&condition.equals("CERRADO")&&!cocina.usaCocina(saleId,original.getIdPedidoLinea());
            if(restock&&(!product.getTipo().equals("PRODUCTO")||product.getIdUnidadBase()==null||original.getIdRecetaVersion()!=null))
                operacionVentaService.conflicto("La reposición requiere un producto vendible directo, con unidad base y sin receta");
            BigDecimal amountBefore=devoluciones.importeDevueltoPorLinea(saleId,original.getIdPedidoLinea());
            BigDecimal cumulativeAmount=cumulativeQuantity.compareTo(original.getCantidad())==0?original.getImporteTotal():original.getImporteTotal()
                    .multiply(cumulativeQuantity).divide(original.getCantidad(),2,RoundingMode.HALF_UP);
            BigDecimal amount=cumulativeAmount.subtract(amountBefore).setScale(2);if(amount.signum()<=0)operacionVentaService.conflicto("La cantidad indicada no genera importe reembolsable");
            prepared.add(new LineaDevolucionPreparada(original,product,item.cantidad(),amount,condition,restock));total=total.add(amount);
        }
        total=total.setScale(2);
        if(devoluciones.importeDevuelto(saleId).add(total).compareTo(sale.getImporteTotal())>0)operacionVentaService.conflicto("El reembolso acumulado supera el importe pagado por esta venta");
        BigDecimal balance=session.getFondoInicial().add(movimientosCaja.balance(session.getIdSesionCaja()));if(balance.compareTo(total)<0)operacionVentaService.conflicto("Efectivo insuficiente en caja para el reembolso");
        res.restaurante.restaurante.ventas.entidad.Devolucion refund=devoluciones.saveAndFlush(new res.restaurante.restaurante.ventas.entidad.Devolucion(saleId,branch,session.getIdSesionCaja(),actor.userId(),total,reason,idempotency,fingerprint));
        for(LineaDevolucionPreparada item:prepared){
            res.restaurante.restaurante.ventas.entidad.DevolucionLinea refundLine=lineasDevolucion.saveAndFlush(new res.restaurante.restaurante.ventas.entidad.DevolucionLinea(refund.getIdDevolucion(),item.original().getIdPedidoLinea(),item.original().getIdProducto(),item.quantity(),item.amount(),item.condition(),item.restock()));
            cocina.liberarDevueltas(branch,saleId,item.original().getIdPedidoLinea(),refundLine.getIdDevolucionLinea(),
                    item.quantity(),item.original().getCantidad());
            if(item.restock())inventario.reponerProductoDevuelto(actor,branch,saleId,refund.getIdDevolucion(),refundLine.getIdDevolucionLinea(),item.original().getIdProducto(),item.quantity(),reason,"devolucion-"+refund.getIdDevolucion()+"-linea-"+refundLine.getIdDevolucionLinea());
        }
        lineasDevolucion.flush();MovimientoCaja cash=new MovimientoCaja(session.getIdSesionCaja(),"DEVOLUCION",total,"Devolución venta #"+sale.getNumeroOrden(),"devolucion-"+refund.getIdDevolucion());cash.vincularDevolucion(refund.getIdDevolucion());movimientosCaja.saveAndFlush(cash);
        return dtoDevolucion(refund);
    }

    VentaDto.Devolucion devolucion(JwtUser actor,Long branch,Long refundId){operacionVentaService.autorizar(actor,branch,"ventas.consultar");return dtoDevolucion(devoluciones.findById(refundId).filter(d->d.getIdSucursal().equals(branch)).orElseThrow(()->operacionVentaService.noEncontrado("Devolución inexistente")));}

    VentaDto.Devolucion dtoDevolucion(res.restaurante.restaurante.ventas.entidad.Devolucion record){
        List<VentaDto.DevolucionLinea> items=lineasDevolucion.findAllByIdDevolucionOrderByIdDevolucionLineaAsc(record.getIdDevolucion()).stream().map(item->{
            PedidoLinea original=lineas.findById(item.getIdPedidoLinea()).orElseThrow();
            return new VentaDto.DevolucionLinea(item.getIdProducto(),original.getNombreProducto(),original.getNombreVariante(),item.getCantidad(),item.getImporte(),item.getCondicion(),item.isReponerStock());
        }).toList();
        return new VentaDto.Devolucion(record.getIdDevolucion(),record.getIdVenta(),record.getImporteTotal(),record.getMotivo(),record.getFechaDevolucion(),items);
    }

    record LineaDevolucionPreparada(PedidoLinea original,ProductoCatalogo product,BigDecimal quantity,BigDecimal amount,String condition,boolean restock){}
}
