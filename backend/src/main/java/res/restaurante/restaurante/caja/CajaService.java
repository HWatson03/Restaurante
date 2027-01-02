package res.restaurante.restaurante.caja;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import res.restaurante.restaurante.acceso.AccesoService;
import res.restaurante.restaurante.caja.entidad.*;
import res.restaurante.restaurante.caja.repositorio.*;
import res.restaurante.restaurante.cocina.CocinaEventosService;
import res.restaurante.restaurante.config.security.JwtUser;
import static res.restaurante.restaurante.caja.CajaDto.*;

@Service
@RequiredArgsConstructor
public class CajaService {
    private final AccesoService acceso;
    private final SesionCajaRepository sesiones;
    private final MovimientoCajaRepository movimientos;
    private final GastoRepository gastos;
    private final CustodiaEfectivoRepository custodias;
    private final CustodiaService custodiaService;
    private final GastoService gastoService;
    private final SesionCajaService sesionCajaService;
    private final CocinaEventosService cocinaEventos;

    @Transactional
    public Caja abrir(JwtUser actor,Long branch,BigDecimal fund,Long owner,Long sourceSession){
        sesionCajaService.autorizar(actor,branch,"caja.abrir"); sesionCajaService.dinero(fund,false); Long responsable=owner==null?actor.userId():owner;
        if(!responsable.equals(actor.userId())&&!sesionCajaService.permite(actor,branch,"caja.cerrar_ajena")) sesionCajaService.prohibido();
        if(!acceso.usuarioAsignadoActivo(responsable,branch))sesionCajaService.noEncontrado("El responsable no tiene una asignación activa en esta sucursal");
        sesiones.bloquearSucursal(branch);
        if(sesiones.existsByIdSucursalAndEstado(branch,"ABIERTA")) sesionCajaService.conflicto("La sucursal ya tiene una sesión de caja abierta");
        BigDecimal openingDifference=null;CustodiaEfectivo priorCustody=null;
        if(sourceSession!=null){
            SesionCaja prior=sesionCajaService.caja(branch,sourceSession);
            if(!prior.getEstado().equals("CERRADA"))sesionCajaService.conflicto("El fondo anterior debe provenir de una caja cerrada");
            priorCustody=custodias.bloquearPendiente(sourceSession)
                    .orElseThrow(()->sesionCajaService.noEncontrado("No hay efectivo pendiente de caja anterior"));
            if(priorCustody.getIdSesionCajaSiguiente()!=null)sesionCajaService.conflicto("La custodia ya fue asignada a otra sesión");
            openingDifference=calcularDiferenciaApertura(fund,priorCustody.getSaldoPendiente());
        }else if(custodias.existePendienteEnSucursal(branch)){
            sesionCajaService.conflicto("Hay efectivo pendiente de una caja anterior; vincula la sesión de origen para registrar la diferencia de apertura");
        }
        SesionCaja opened=sesiones.saveAndFlush(new SesionCaja(branch,responsable,fund.setScale(2),actor.userId(),sourceSession,openingDifference));
        if(priorCustody!=null)priorCustody.asignarSiguienteSesion(opened.getIdSesionCaja());
        return dto(opened);
    }

    @Transactional(readOnly=true)
    public List<Caja> listar(JwtUser actor,Long branch){sesionCajaService.autorizar(actor,branch,"gastos.consultar");return sesiones.findAllByIdSucursalOrderByFechaAperturaDesc(branch).stream().map(this::dto).toList();}

    @Transactional(readOnly=true)
    public Caja obtener(JwtUser actor,Long branch,Long id){sesionCajaService.autorizar(actor,branch,"gastos.consultar");return dto(sesionCajaService.caja(branch,id));}

    /** Situación de la sucursal para abrir o atender caja: sesión abierta y custodia pendiente de una caja anterior. Solo lectura. */
    @Transactional(readOnly=true)
    public Turno turno(JwtUser actor,Long branch){
        sesionCajaService.autorizarAlguno(actor,branch,"gastos.consultar","caja.abrir","caja.cerrar","ventas.cobrar");
        Caja abierta=sesiones.findFirstByIdSucursalAndEstado(branch,"ABIERTA").map(this::dto).orElse(null);
        Custodia pendiente=custodias.pendientesEnSucursal(branch).stream().findFirst()
                .map(c->new Custodia(c.getIdCustodiaEfectivo(),c.getIdSesionCaja(),c.getSaldoPendiente(),c.getEstado())).orElse(null);
        return new Turno(abierta,pendiente);
    }

    /** Desglose del efectivo esperado de una sesión. Solo lectura: sirve para contar antes de cerrar. */
    @Transactional(readOnly=true)
    public Resumen resumen(JwtUser actor,Long branch,Long id){
        sesionCajaService.autorizar(actor,branch,"gastos.consultar");
        SesionCaja s=sesionCajaService.caja(branch,id);
        Map<String,BigDecimal> totales=new HashMap<>();
        for(Object[] row:movimientos.totalesPorTipo(id))totales.put((String)row[0],decimal(row[1]));
        BigDecimal esperado=s.getEstado().equals("ABIERTA")?s.getFondoInicial().add(movimientos.balance(id)):s.getEfectivoEsperadoCierre();
        List<PagoMetodo> pagos=movimientos.pagosPorMetodo(id).stream().map(row->new PagoMetodo((String)row[0],decimal(row[1]))).toList();
        return new Resumen(id,s.getEstado(),s.getFondoInicial(),
                totales.getOrDefault("VENTA",BigDecimal.ZERO.setScale(2)).add(totales.getOrDefault("PAGO_ENTRADA",BigDecimal.ZERO)).subtract(totales.getOrDefault("PAGO_SALIDA",BigDecimal.ZERO)),
                totales.getOrDefault("DEVOLUCION",BigDecimal.ZERO.setScale(2)),
                totales.getOrDefault("DEPOSITO",BigDecimal.ZERO.setScale(2)).add(totales.getOrDefault("AJUSTE_CUSTODIA",BigDecimal.ZERO.setScale(2))),
                totales.getOrDefault("RETIRO",BigDecimal.ZERO.setScale(2)),
                totales.getOrDefault("GASTO",BigDecimal.ZERO.setScale(2)),
                totales.getOrDefault("RETIRO_CUSTODIA",BigDecimal.ZERO.setScale(2)),
                esperado,movimientos.cantidadVentas(id).longValue(),pagos);
    }

    @Transactional
    public Caja cerrar(JwtUser actor,Long branch,Long id,BigDecimal counted,String reason){
        sesionCajaService.dinero(counted,false); sesiones.bloquearOperacion(id); SesionCaja s=sesiones.bloquearPorId(id,branch).orElseThrow(()->sesionCajaService.noEncontrado("Sesión de caja inexistente"));
        sesionCajaService.autorizar(actor,branch,"caja.cerrar");
        boolean ajena=!s.getIdResponsable().equals(actor.userId());
        if(ajena&&!sesionCajaService.permite(actor,branch,"caja.cerrar_ajena")) sesionCajaService.prohibido();
        if(!s.getEstado().equals("ABIERTA")) sesionCajaService.conflicto("La caja ya está cerrada");
        BigDecimal expected=s.getFondoInicial().add(movimientos.balance(id));
        BigDecimal difference=counted.setScale(2).subtract(expected).setScale(2);
        String why=(reason==null||reason.isBlank())?null:sesionCajaService.texto(reason,240);
        if(difference.signum()!=0&&why==null)sesionCajaService.invalido("El motivo es obligatorio cuando el efectivo contado difiere del esperado");
        if(ajena&&why==null)sesionCajaService.invalido("El motivo es obligatorio al cerrar una caja ajena");
        if(counted.signum()>0){String custodyKey="cierre-custodia-"+id;if(movimientos.existsByIdSesionCajaAndIdempotencyKey(id,custodyKey))sesionCajaService.conflicto("Ya existe custodia registrada para el cierre");MovimientoCaja source=movimientos.saveAndFlush(new MovimientoCaja(id,"RETIRO_CUSTODIA",counted.setScale(2),"Efectivo contado al cierre",custodyKey));custodias.save(new CustodiaEfectivo(id,source.getIdMovimientoCaja(),counted.setScale(2)));}
        sesiones.liberarPendientes(id,branch);
        s.cerrar(expected,counted.setScale(2),actor.userId(),why);
        cocinaEventos.notificarDespuesDeCommit(branch,"cierre_caja");
        return dto(s);
    }

    @Transactional
    public Movimiento efectivo(JwtUser actor,Long branch,Long id,String type,MovimientoRequest r,String key){
        sesionCajaService.autorizar(actor,branch,"caja.retiros");sesiones.bloquearOperacion(id); SesionCaja s=sesionCajaService.cajaAbierta(branch,id); sesionCajaService.responsable(actor,s);sesionCajaService.dinero(r.monto(),true);
        String k=sesionCajaService.clave(key); String ref=sesionCajaService.texto(r.referencia(),160); var previous=movimientos.findByIdSesionCajaAndIdempotencyKey(id,k);
        if(previous.isPresent()){MovimientoCaja m=previous.get();if(!m.getTipo().equals(type)||m.getMonto().compareTo(r.monto())!=0||!m.getReferencia().equals(ref))sesionCajaService.conflicto("La clave idempotente ya se usó con otro contenido");return dto(m);}
        BigDecimal disponible=s.getFondoInicial().add(movimientos.balance(id));
        if(type.equals("RETIRO")&&disponible.compareTo(r.monto())<0)sesionCajaService.conflicto("Efectivo insuficiente en caja. Disponible: "+disponible.setScale(2).toPlainString());
        MovimientoCaja m=movimientos.saveAndFlush(new MovimientoCaja(id,type,r.monto().setScale(2),ref,k));return dto(m);
    }

    @Transactional
    public Categoria crearCategoria(JwtUser actor,Long branch,String name) {
        return gastoService.crearCategoria(actor, branch, name);
    }

    @Transactional(readOnly=true)
    public List<Categoria> categorias(JwtUser actor,Long branch) {
        return gastoService.categorias(actor, branch);
    }

    @Transactional
    public CajaDto.Gasto gasto(JwtUser actor,Long branch,Long session,GastoRequest r,String key) {
        return gastoService.gasto(actor, branch, session, r, key);
    }

    @Transactional
    public CajaDto.Gasto corregirGasto(JwtUser actor,Long branch,Long id,String reason,String key) {
        return gastoService.corregirGasto(actor, branch, id, reason, key);
    }

    @Transactional(readOnly=true)
    public List<CajaDto.Gasto> gastos(JwtUser actor,Long branch) {
        return gastoService.gastos(actor, branch);
    }

    @Transactional
    public Custodia entregarCustodia(JwtUser actor,Long branch,Long session,Long id,BigDecimal amount,String reference,String key) {
        return custodiaService.entregarCustodia(actor, branch, session, id, amount, reference, key);
    }

    @Transactional(readOnly=true)
    public List<Custodia> custodias(JwtUser actor,Long branch,Long session) {
        return custodiaService.custodias(actor, branch, session);
    }

    private Caja dto(SesionCaja s){BigDecimal expected=s.getEstado().equals("ABIERTA")?s.getFondoInicial().add(movimientos.balance(s.getIdSesionCaja())):s.getEfectivoEsperadoCierre();return new Caja(s.getIdSesionCaja(),s.getEstado(),s.getIdResponsable(),s.getIdActorApertura(),s.getIdActorCierre(),s.getFondoInicial(),s.getIdSesionCajaOrigen(),s.getDiferenciaFondoAnterior(),expected,s.getEfectivoContadoCierre(),s.getDiferenciaCierre(),s.getFechaApertura(),s.getFechaCierre(),s.getMotivoCierre());}

    private Movimiento dto(MovimientoCaja m){return new Movimiento(m.getIdMovimientoCaja(),m.getTipo(),m.getMonto(),m.getReferencia(),m.getFechaCreacion());}

    static void validarDinero(BigDecimal amount,boolean positive){if(amount==null||(positive?amount.signum()<=0:amount.signum()<0)||amount.scale()>2||amount.precision()>18)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Monto inválido; use hasta dos decimales");}

    static BigDecimal calcularDiferencia(BigDecimal expected,BigDecimal counted){return counted.subtract(expected).setScale(2);}

    static BigDecimal calcularDiferenciaApertura(BigDecimal counted,BigDecimal pending){return counted.subtract(pending).setScale(2);}

    static BigDecimal decimal(Object value){return value instanceof BigDecimal b?b.setScale(2):new BigDecimal(value.toString()).setScale(2);}
}
