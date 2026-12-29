package res.restaurante.restaurante.ventas;

import java.math.BigDecimal;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import res.restaurante.restaurante.caja.entidad.MovimientoCaja;
import res.restaurante.restaurante.caja.entidad.SesionCaja;
import res.restaurante.restaurante.caja.repositorio.MovimientoCajaRepository;
import res.restaurante.restaurante.config.security.JwtUser;
import res.restaurante.restaurante.ventas.entidad.*;
import res.restaurante.restaurante.ventas.repositorio.*;
import static res.restaurante.restaurante.ventas.VentaDto.*;

@Service
@RequiredArgsConstructor
class CorreccionPagoService {
    private final MovimientoCajaRepository movimientosCaja;
    private final VentaRepository ventas;
    private final CorreccionPagoRepository correcciones;
    private final OperacionVentaService operacionVentaService;
    private final PagoVentaService pagoVentaService;

    VentaDto.Venta corregirPago(JwtUser actor,Long branch,Long saleId,CorreccionSolicitud request,String key){
        operacionVentaService.autorizar(actor,branch,"ventas.corregir_pago");
        String k=operacionVentaService.clave(key);
        if(k.length()>100)operacionVentaService.invalido("La clave supera los 100 caracteres");
        if(request==null || request.metodo()==null || !Set.of("QR","EFECTIVO").contains(request.metodo())
                || request.motivo()==null || request.motivo().isBlank() || request.motivo().trim().length()>240
                || request.revisionPago()==null)operacionVentaService.invalido("Indica método, motivo y revisión de pago");
        boolean qr=request.metodo().equals("QR");
        if(qr && !Boolean.TRUE.equals(request.qrConfirmado()))operacionVentaService.invalido("Confirma la recepción del QR");
        if(!qr && request.efectivoRecibido()==null)operacionVentaService.invalido("Indica el efectivo recibido");
        String fingerprint=operacionVentaService.huella(saleId+"|"+actor.userId()+"|"+request.revisionPago()+"|"+request.metodo()
                +"|"+request.efectivoRecibido()+"|"+request.qrConfirmado()+"|"+request.motivo().trim());
        ventas.bloquearIdempotencia(branch,k);
        var sale=ventas.bloquear(saleId,branch).orElseThrow(()->operacionVentaService.noEncontrado("Venta inexistente"));
        var previa=correcciones.findByIdSucursalAndClaveIdempotencia(branch,k);
        if(previa.isPresent()){
            if(!previa.get().getHuella().equals(fingerprint))operacionVentaService.conflicto("Idempotency-Key usada con otros datos");
            return pagoVentaService.dtoVenta(sale);
        }
        SesionCaja session=operacionVentaService.sesionAbierta(actor,branch,sale.getIdSesionCaja());
        var actual=pagoVentaService.dtoVenta(sale);
        if(!actual.revisionPago().equals(request.revisionPago()))operacionVentaService.conflicto("El pago cambió. Vuelve a consultar la venta");
        String anterior=actual.pagos().size()==1?actual.pagos().getFirst().metodo():"MIXTO";
        if(anterior.equals(request.metodo()))operacionVentaService.invalido("El pago ya tiene ese método");
        BigDecimal efectivo=qr?BigDecimal.ZERO:sale.getImporteTotal();
        BigDecimal recibido=pagoVentaService.validarRecibido(request.efectivoRecibido(),efectivo);
        BigDecimal diferencia=efectivo.subtract(pagoVentaService.efectivo(actual.pagos()));
        if(diferencia.signum()<0 && session.getFondoInicial().add(movimientosCaja.balance(session.getIdSesionCaja()))
                .add(diferencia).signum()<0)operacionVentaService.conflicto("La corrección dejaría la caja con saldo negativo");
        var correccion=correcciones.saveAndFlush(new CorreccionPago(sale,actor.userId(),anterior,request.metodo(),
                recibido,request.motivo().trim(),k,fingerprint));
        var movimiento=new MovimientoCaja(session.getIdSesionCaja(),qr?"PAGO_SALIDA":"PAGO_ENTRADA",diferencia.abs(),
                "Corrección de pago #"+sale.getNumeroOrden(),"correccion-pago-"+correccion.getIdCorreccionPago());
        movimiento.vincularCorreccion(correccion.getIdCorreccionPago());
        movimientosCaja.saveAndFlush(movimiento);
        return pagoVentaService.dtoVenta(sale);
    }
}
