package res.restaurante.restaurante.ventas;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import res.restaurante.restaurante.caja.repositorio.SesionCajaRepository;
import res.restaurante.restaurante.ventas.entidad.*;
import res.restaurante.restaurante.ventas.repositorio.*;
import static res.restaurante.restaurante.ventas.VentaDto.*;

@Service
@RequiredArgsConstructor
class PagoVentaService {
    private final SesionCajaRepository sesiones;
    private final PedidoBorradorRepository pedidos;
    private final PedidoLineaRepository lineas;
    private final CorreccionPagoRepository correcciones;
    private final PagoVentaRepository pagos;
    private final OperacionVentaService operacionVentaService;

    BigDecimal validarRecibido(BigDecimal recibido,BigDecimal efectivo){
        if(recibido==null)return efectivo.signum()>0?efectivo:null;
        if(efectivo.signum()==0 || recibido.scale()>2 || recibido.precision()-recibido.scale()>16
                || recibido.compareTo(efectivo)<0)operacionVentaService.invalido("Verifica el efectivo recibido y el importe a cubrir");
        return recibido.setScale(2);
    }

    BigDecimal efectivo(List<Pago> pagosActuales){
        return pagosActuales.stream().filter(p->p.metodo().equals("EFECTIVO")).map(Pago::monto)
                .reduce(BigDecimal.ZERO,BigDecimal::add);
    }

    VentaDto.Venta dtoVenta(res.restaurante.restaurante.ventas.entidad.Venta sale){
        PedidoBorrador order=pedidos.findById(sale.getIdPedido()).orElseThrow();
        List<Linea> items=lineas.findAllByIdPedidoOrderByIdPedidoLineaAsc(order.getIdPedido()).stream().map(l->new Linea(l.getIdProducto(),l.getIdVarianteProducto(),l.getNombreProducto(),l.getNombreVariante(),l.getCantidad(),l.getPrecioUnitario(),l.getImporteTotal(),l.getIdRecetaVersion())).toList();
        List<Pago> tender=pagos.findAllByIdVentaOrderByIdPagoVentaAsc(sale.getIdVenta()).stream().map(p->new Pago(p.getMetodo(),p.getMonto(),p.isQrConfirmado(),p.getReferencia())).toList();
        var ultima=correcciones.findFirstByIdVentaOrderByIdCorreccionPagoDesc(sale.getIdVenta());
        BigDecimal recibido=sale.getEfectivoRecibido();
        if(ultima.isPresent()){
            var c=ultima.get();
            tender=List.of(new Pago(c.getMetodo(),sale.getImporteTotal(),c.getMetodo().equals("QR"),null));
            recibido=c.getEfectivoRecibido();
        }
        boolean abierta=sesiones.findById(sale.getIdSesionCaja()).map(s->s.getEstado().equals("ABIERTA")).orElse(false);
        return new VentaDto.Venta(sale.getIdVenta(),sale.getIdPedido(),sale.getFechaOperativa(),sale.getNumeroOrden(),sale.getImporteTotal(),sale.getFechaCobro(),items,tender,
                recibido,recibido==null?null:recibido.subtract(efectivo(tender)),ultima.map(CorreccionPago::getIdCorreccionPago).orElse(0L),abierta,sale.getNombreReferencia(),sale.isParaLlevar(),order.getCanal());
    }

    List<PagoNormalizado> normalizarPagos(List<PagoSolicitud> values){
        if(values==null||values.isEmpty()||values.size()>2)operacionVentaService.invalido("Indica uno o dos métodos de pago");List<PagoNormalizado> out=new ArrayList<>();Set<String> methods=new HashSet<>();
        for(PagoSolicitud payment:values){if(payment==null||payment.monto()==null||payment.monto().signum()<=0||payment.monto().scale()>2||payment.monto().precision()>18)operacionVentaService.invalido("El monto de cada pago debe ser positivo y tener hasta dos decimales");
            String method=payment.metodo()==null?"":payment.metodo().trim().toUpperCase();if(!Set.of("EFECTIVO","QR").contains(method)||!methods.add(method))operacionVentaService.invalido("Método de pago inválido o repetido");
            boolean confirmed=Boolean.TRUE.equals(payment.qrConfirmado());if(method.equals("QR")&&!confirmed)operacionVentaService.invalido("El QR debe confirmarse manualmente antes del cobro");
            out.add(new PagoNormalizado(method,payment.monto().setScale(2),confirmed,operacionVentaService.textoOpcional(payment.referencia(),160)));
        }
        return out.stream().sorted(Comparator.comparing(PagoNormalizado::metodo)).toList();
    }

    record PagoNormalizado(String metodo,BigDecimal monto,boolean qrConfirmado,String referencia){}
}
