package res.restaurante.restaurante.caja;

import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import res.restaurante.restaurante.caja.entidad.*;
import res.restaurante.restaurante.caja.repositorio.*;
import res.restaurante.restaurante.config.security.JwtUser;
import static res.restaurante.restaurante.caja.CajaDto.*;

@Service
@RequiredArgsConstructor
class CustodiaService {
    private final CustodiaEfectivoRepository custodias;
    private final RetiroPropietarioRepository retiros;
    private final SesionCajaService sesionCajaService;

    Custodia entregarCustodia(JwtUser actor,Long branch,Long session,Long id,BigDecimal amount,String reference,String key){
        sesionCajaService.autorizar(actor,branch,"caja.retiros");CustodiaEfectivo c=custodias.bloquear(id,session).orElseThrow(()->sesionCajaService.noEncontrado("Custodia pendiente inexistente"));SesionCaja closed=sesionCajaService.caja(branch,session);if(!closed.getEstado().equals("CERRADA"))sesionCajaService.conflicto("El retiro del dueño solo se registra después del cierre");sesionCajaService.dinero(amount,true);
        String k=sesionCajaService.clave(key);String ref=sesionCajaService.texto(reference,160);var previous=retiros.findByIdempotencyKey(k);if(previous.isPresent()){RetiroPropietario old=previous.get();if(!old.getIdCustodiaEfectivo().equals(id)||old.getMonto().compareTo(amount)!=0||!old.getReferencia().equals(ref))sesionCajaService.conflicto("La clave idempotente ya se usó con otro contenido");return new Custodia(c.getIdCustodiaEfectivo(),session,c.getSaldoPendiente(),c.getEstado());}
        if(c.getIdSesionCajaSiguiente()!=null)sesionCajaService.conflicto("La custodia ya fue transferida a la siguiente apertura");
        if(c.getSaldoPendiente().compareTo(amount)<0)sesionCajaService.conflicto("El monto supera el efectivo pendiente");retiros.save(new RetiroPropietario(id,amount.setScale(2),ref,k));c.entregar(amount.setScale(2));return new Custodia(c.getIdCustodiaEfectivo(),session,c.getSaldoPendiente(),c.getEstado());
    }

    List<Custodia> custodias(JwtUser actor,Long branch,Long session){sesionCajaService.autorizar(actor,branch,"caja.retiros");sesionCajaService.caja(branch,session);return custodias.findAllByIdSesionCajaOrderByFechaCreacionDesc(session).stream().map(c->new Custodia(c.getIdCustodiaEfectivo(),session,c.getSaldoPendiente(),c.getEstado())).toList();}
}
