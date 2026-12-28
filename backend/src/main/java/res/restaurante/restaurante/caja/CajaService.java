package res.restaurante.restaurante.caja;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import res.restaurante.restaurante.acceso.AccesoService;
import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.caja.entidad.*;
import res.restaurante.restaurante.caja.repositorio.*;
import res.restaurante.restaurante.inventario.InventarioService;
import res.restaurante.restaurante.config.security.JwtUser;
import static res.restaurante.restaurante.caja.CajaDto.*;

@Service
public class CajaService {
    private final AccesoService acceso; private final SucursalRepository sucursales;
    private final SesionCajaRepository sesiones; private final MovimientoCajaRepository movimientos;
    private final CategoriaGastoRepository categorias; private final GastoRepository gastos;
    private final ComprobanteGastoRepository comprobantes; private final ProveedorCajaRepository proveedores;
    private final CustodiaEfectivoRepository custodias; private final InventarioService inventario; private final RetiroPropietarioRepository retiros;
    public CajaService(AccesoService acceso,SucursalRepository sucursales,SesionCajaRepository sesiones,MovimientoCajaRepository movimientos,
            CategoriaGastoRepository categorias,GastoRepository gastos,ComprobanteGastoRepository comprobantes,
            ProveedorCajaRepository proveedores,CustodiaEfectivoRepository custodias,InventarioService inventario,RetiroPropietarioRepository retiros){this.acceso=acceso;this.sucursales=sucursales;this.sesiones=sesiones;this.movimientos=movimientos;this.categorias=categorias;this.gastos=gastos;this.comprobantes=comprobantes;this.proveedores=proveedores;this.custodias=custodias;this.inventario=inventario;this.retiros=retiros;}

    @Transactional
    public Caja abrir(JwtUser actor,Long branch,BigDecimal fund,Long owner,Long sourceSession){
        autorizar(actor,branch,"caja.abrir"); dinero(fund,false); Long responsable=owner==null?actor.userId():owner;
        if(!responsable.equals(actor.userId())&&!permite(actor,branch,"caja.cerrar_ajena")) prohibido();
        if(!acceso.usuarioAsignadoActivo(responsable,branch))noEncontrado("El responsable no tiene una asignación activa en esta sucursal");
        sesiones.bloquearSucursal(branch);
        if(sesiones.existsByIdSucursalAndEstado(branch,"ABIERTA")) conflicto("La sucursal ya tiene una sesión de caja abierta");
        BigDecimal openingDifference=null;CustodiaEfectivo priorCustody=null;
        if(sourceSession!=null){
            SesionCaja prior=caja(branch,sourceSession);
            if(!prior.getEstado().equals("CERRADA"))conflicto("El fondo anterior debe provenir de una caja cerrada");
            priorCustody=custodias.bloquearPendiente(sourceSession)
                    .orElseThrow(()->noEncontrado("No hay efectivo pendiente de caja anterior"));
            if(priorCustody.getIdSesionCajaSiguiente()!=null)conflicto("La custodia ya fue asignada a otra sesión");
            openingDifference=calcularDiferenciaApertura(fund,priorCustody.getSaldoPendiente());
        }else if(custodias.existePendienteEnSucursal(branch)){
            conflicto("Hay efectivo pendiente de una caja anterior; vincula la sesión de origen para registrar la diferencia de apertura");
        }
        SesionCaja opened=sesiones.saveAndFlush(new SesionCaja(branch,responsable,fund.setScale(2),actor.userId(),sourceSession,openingDifference));
        if(priorCustody!=null)priorCustody.asignarSiguienteSesion(opened.getIdSesionCaja());
        return dto(opened);
    }
    @Transactional(readOnly=true)
    public List<Caja> listar(JwtUser actor,Long branch){autorizar(actor,branch,"gastos.consultar");return sesiones.findAllByIdSucursalOrderByFechaAperturaDesc(branch).stream().map(this::dto).toList();}
    @Transactional(readOnly=true)
    public Caja obtener(JwtUser actor,Long branch,Long id){autorizar(actor,branch,"gastos.consultar");return dto(caja(branch,id));}
    /** Situación de la sucursal para abrir o atender caja: sesión abierta y custodia pendiente de una caja anterior. Solo lectura. */
    @Transactional(readOnly=true)
    public Turno turno(JwtUser actor,Long branch){
        autorizar(actor,branch,"gastos.consultar");
        Caja abierta=sesiones.findFirstByIdSucursalAndEstado(branch,"ABIERTA").map(this::dto).orElse(null);
        Custodia pendiente=custodias.pendientesEnSucursal(branch).stream().findFirst()
                .map(c->new Custodia(c.getIdCustodiaEfectivo(),c.getIdSesionCaja(),c.getSaldoPendiente(),c.getEstado())).orElse(null);
        return new Turno(abierta,pendiente);
    }
    /** Desglose del efectivo esperado de una sesión. Solo lectura: sirve para contar antes de cerrar. */
    @Transactional(readOnly=true)
    public Resumen resumen(JwtUser actor,Long branch,Long id){
        autorizar(actor,branch,"gastos.consultar");
        SesionCaja s=caja(branch,id);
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
        dinero(counted,false); sesiones.bloquearOperacion(id); SesionCaja s=sesiones.bloquearPorId(id,branch).orElseThrow(()->noEncontrado("Sesión de caja inexistente"));
        autorizar(actor,branch,"caja.cerrar");
        boolean ajena=!s.getIdResponsable().equals(actor.userId());
        if(ajena&&!permite(actor,branch,"caja.cerrar_ajena")) prohibido();
        if(!s.getEstado().equals("ABIERTA")) conflicto("La caja ya está cerrada");
        BigDecimal expected=s.getFondoInicial().add(movimientos.balance(id));
        BigDecimal difference=counted.setScale(2).subtract(expected).setScale(2);
        String why=(reason==null||reason.isBlank())?null:texto(reason,240);
        if(difference.signum()!=0&&why==null)invalido("El motivo es obligatorio cuando el efectivo contado difiere del esperado");
        if(ajena&&why==null)invalido("El motivo es obligatorio al cerrar una caja ajena");
        if(counted.signum()>0){String custodyKey="cierre-custodia-"+id;if(movimientos.existsByIdSesionCajaAndIdempotencyKey(id,custodyKey))conflicto("Ya existe custodia registrada para el cierre");MovimientoCaja source=movimientos.saveAndFlush(new MovimientoCaja(id,"RETIRO_CUSTODIA",counted.setScale(2),"Efectivo contado al cierre",custodyKey));custodias.save(new CustodiaEfectivo(id,source.getIdMovimientoCaja(),counted.setScale(2)));}
        sesiones.liberarPendientes(id,branch);
        s.cerrar(expected,counted.setScale(2),actor.userId(),why);
        return dto(s);
    }
    @Transactional
    public Movimiento efectivo(JwtUser actor,Long branch,Long id,String type,MovimientoRequest r,String key){
        autorizar(actor,branch,"caja.retiros");sesiones.bloquearOperacion(id); SesionCaja s=cajaAbierta(branch,id); responsable(actor,s);dinero(r.monto(),true);
        String k=clave(key); String ref=texto(r.referencia(),160); var previous=movimientos.findByIdSesionCajaAndIdempotencyKey(id,k);
        if(previous.isPresent()){MovimientoCaja m=previous.get();if(!m.getTipo().equals(type)||m.getMonto().compareTo(r.monto())!=0||!m.getReferencia().equals(ref))conflicto("La clave idempotente ya se usó con otro contenido");return dto(m);}
        BigDecimal disponible=s.getFondoInicial().add(movimientos.balance(id));
        if(type.equals("RETIRO")&&disponible.compareTo(r.monto())<0)conflicto("Efectivo insuficiente en caja. Disponible: "+disponible.setScale(2).toPlainString());
        MovimientoCaja m=movimientos.saveAndFlush(new MovimientoCaja(id,type,r.monto().setScale(2),ref,k));return dto(m);
    }
    @Transactional
    public Categoria crearCategoria(JwtUser actor,Long branch,String name){autorizar(actor,branch,"gastos.categorias.administrar");String n=texto(name,100);if(categorias.existsByIdSucursalAndNombreIgnoreCase(branch,n))conflicto("La categoría ya existe");return dto(categorias.save(new CategoriaGasto(branch,n)));}
    @Transactional(readOnly=true)
    public List<Categoria> categorias(JwtUser actor,Long branch){autorizar(actor,branch,"gastos.consultar");return categorias.findAllByIdSucursalOrderByNombreAsc(branch).stream().map(this::dto).toList();}
    @Transactional
    public CajaDto.Gasto gasto(JwtUser actor,Long branch,Long session,GastoRequest r,String key){
        autorizar(actor,branch,"gastos.registrar");sesiones.bloquearOperacion(session);SesionCaja s=cajaAbierta(branch,session);responsable(actor,s);dinero(r.monto(),true);
        String k=clave(key),description=texto(r.descripcion(),240);CategoriaGasto category=categorias.findByIdCategoriaGastoAndIdSucursalAndActivaTrue(r.idCategoria(),branch).orElseThrow(()->noEncontrado("Categoría de gasto inexistente"));
        String method=r.metodoPago()==null?"":r.metodoPago();if(!method.equals("EFECTIVO")&&!method.equals("OTRO"))invalido("Método de pago debe ser EFECTIVO u OTRO");
        if(r.idProveedor()!=null&&!proveedores.existsByIdProveedorAndIdSucursalAndActivoTrue(r.idProveedor(),branch))noEncontrado("Proveedor inexistente en sucursal");
        if(r.idRecepcionInventario()!=null&&r.idProveedor()==null)invalido("Una compra vinculada a inventario requiere proveedor");
        if(r.idRecepcionInventario()!=null)inventario.validarRecepcionParaGasto(actor,branch,r.idRecepcionInventario());
        if((r.idProducto()==null)!=(r.cantidadInventario()==null))invalido("La entrada de inventario requiere artículo y cantidad juntos");
        if(r.idProducto()!=null&&r.idProveedor()==null)invalido("Una compra controlada requiere proveedor");
        var prior=gastos.findByIdSesionCajaAndClaveIdempotencia(session,k);if(prior.isPresent()){res.restaurante.restaurante.caja.entidad.Gasto g=prior.get();if(g.getMonto().compareTo(r.monto())!=0||!g.getDescripcion().equals(description)||!g.getMetodoPago().equals(method)||!g.getIdCategoriaGasto().equals(r.idCategoria())||!java.util.Objects.equals(g.getIdProveedor(),r.idProveedor())||!java.util.Objects.equals(g.getIdRecepcionInventario(),r.idRecepcionInventario())||!java.util.Objects.equals(g.getFechaComprobante(),r.fechaComprobante())||!java.util.Objects.equals(g.getIdProducto(),r.idProducto())||!java.util.Objects.equals(g.getCantidadInventario(),r.cantidadInventario()))conflicto("La clave idempotente ya se usó con otro contenido");return dto(g);}
        BigDecimal disponible=s.getFondoInicial().add(movimientos.balance(session));
        if(method.equals("EFECTIVO")&&disponible.compareTo(r.monto())<0)conflicto("Efectivo insuficiente en caja. Disponible: "+disponible.setScale(2).toPlainString());
        if(r.idProducto()!=null&&r.idRecepcionInventario()!=null)invalido("No envíes la recepción y el artículo: la entrada se generará en esta operación");
        Long inventoryMovementId=r.idRecepcionInventario();
        if(r.idProducto()!=null){var movement=inventario.registrarEntrada(actor,branch,r.idProducto(),new res.restaurante.restaurante.inventario.InventarioDto.LoteSolicitud(r.cantidadInventario(),null,null,description,k),false);inventoryMovementId=movement.idMovimientoInventario();}
        res.restaurante.restaurante.caja.entidad.Gasto g=gastos.saveAndFlush(new res.restaurante.restaurante.caja.entidad.Gasto(branch,session,category.getIdCategoriaGasto(),description,r.monto().setScale(2),method,r.idProveedor(),r.idProducto(),r.cantidadInventario(),r.fechaComprobante(),k));
        if(inventoryMovementId!=null)g.vincularRecepcion(inventoryMovementId);
        if(method.equals("EFECTIVO")){MovimientoCaja movement=movimientos.saveAndFlush(new MovimientoCaja(session,"GASTO",r.monto().setScale(2),description,k));movement.vincularGasto(g.getIdGasto());}
        return dto(g);
    }
    @Transactional
    public CajaDto.Gasto corregirGasto(JwtUser actor,Long branch,Long id,String reason,String key){
        autorizar(actor,branch,"gastos.corregir");res.restaurante.restaurante.caja.entidad.Gasto g=gastos.bloquear(id,branch).orElseThrow(()->noEncontrado("Gasto inexistente"));String k=clave(key),why=texto(reason,240);
        var prior=gastos.findByIdGastoRevertido(id);if(prior.isPresent()){res.restaurante.restaurante.caja.entidad.Gasto replay=prior.get();if(!replay.getClaveIdempotencia().equals(k)||!replay.getDescripcion().equals(why))conflicto("El gasto ya fue corregido con otra solicitud");return dto(replay);}
        if(!g.getEstado().equals("REGISTRADO"))conflicto("El gasto ya fue corregido");
        SesionCaja destination=sesiones.findByIdSucursalAndIdResponsableAndEstado(branch,actor.userId(),"ABIERTA").orElseThrow(()->conflictoCaja("Para corregir un gasto debe haber una caja propia abierta en la sucursal"));
        sesiones.bloquearOperacion(destination.getIdSesionCaja());destination=sesiones.bloquearPorId(destination.getIdSesionCaja(),branch).orElseThrow(()->noEncontrado("Sesión inexistente"));
        if(!destination.getEstado().equals("ABIERTA")||!destination.getIdResponsable().equals(actor.userId()))conflicto("La caja de corrección ya no está abierta o no pertenece al usuario");
        var duplicateKey=gastos.findByIdSesionCajaAndClaveIdempotencia(destination.getIdSesionCaja(),k);if(duplicateKey.isPresent())conflicto("La clave idempotente ya fue usada en esta caja");
        res.restaurante.restaurante.caja.entidad.Gasto reversal=gastos.saveAndFlush(new res.restaurante.restaurante.caja.entidad.Gasto(branch,destination.getIdSesionCaja(),g.getIdCategoriaGasto(),why,g.getMonto(),g.getMetodoPago(),g.getIdProveedor(),g.getIdProducto(),g.getCantidadInventario(),g.getFechaComprobante(),k));reversal.revertir(g.getIdGasto());g.revertir(reversal.getIdGasto());
        if(g.getMetodoPago().equals("EFECTIVO")){MovimientoCaja movement=movimientos.saveAndFlush(new MovimientoCaja(destination.getIdSesionCaja(),"DEPOSITO",g.getMonto(),"Reversión gasto #"+id,k));movement.vincularGasto(reversal.getIdGasto());}
        if(g.getIdRecepcionInventario()!=null)inventario.revertir(actor,branch,g.getIdRecepcionInventario(),"Corrección de gasto #"+id,k);
        return dto(reversal);
    }
    @Transactional(readOnly=true)
    public List<CajaDto.Gasto> gastos(JwtUser actor,Long branch){autorizar(actor,branch,"gastos.consultar");return gastos.findAllByIdSucursalOrderByFechaCreacionDesc(branch).stream().map(this::dto).toList();}
    @Transactional
    public Custodia entregarCustodia(JwtUser actor,Long branch,Long session,Long id,BigDecimal amount,String reference,String key){
        autorizar(actor,branch,"caja.retiros");CustodiaEfectivo c=custodias.bloquear(id,session).orElseThrow(()->noEncontrado("Custodia pendiente inexistente"));SesionCaja closed=caja(branch,session);if(!closed.getEstado().equals("CERRADA"))conflicto("El retiro del dueño solo se registra después del cierre");dinero(amount,true);
        String k=clave(key);String ref=texto(reference,160);var previous=retiros.findByIdempotencyKey(k);if(previous.isPresent()){RetiroPropietario old=previous.get();if(!old.getIdCustodiaEfectivo().equals(id)||old.getMonto().compareTo(amount)!=0||!old.getReferencia().equals(ref))conflicto("La clave idempotente ya se usó con otro contenido");return new Custodia(c.getIdCustodiaEfectivo(),session,c.getSaldoPendiente(),c.getEstado());}
        if(c.getIdSesionCajaSiguiente()!=null)conflicto("La custodia ya fue transferida a la siguiente apertura");
        if(c.getSaldoPendiente().compareTo(amount)<0)conflicto("El monto supera el efectivo pendiente");retiros.save(new RetiroPropietario(id,amount.setScale(2),ref,k));c.entregar(amount.setScale(2));return new Custodia(c.getIdCustodiaEfectivo(),session,c.getSaldoPendiente(),c.getEstado());
    }
    @Transactional(readOnly=true)
    public List<Custodia> custodias(JwtUser actor,Long branch,Long session){autorizar(actor,branch,"caja.retiros");caja(branch,session);return custodias.findAllByIdSesionCajaOrderByFechaCreacionDesc(session).stream().map(c->new Custodia(c.getIdCustodiaEfectivo(),session,c.getSaldoPendiente(),c.getEstado())).toList();}

    private SesionCaja cajaAbierta(Long branch,Long id){SesionCaja s=sesiones.bloquearPorId(id,branch).orElseThrow(()->noEncontrado("Sesión inexistente"));if(!s.getEstado().equals("ABIERTA"))conflicto("La caja está cerrada");return s;}
    private SesionCaja caja(Long branch,Long id){return sesiones.findByIdSesionCajaAndIdSucursal(id,branch).orElseThrow(()->noEncontrado("Sesión inexistente"));}
    private void responsable(JwtUser actor,SesionCaja s){if(!s.getIdResponsable().equals(actor.userId()))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"La caja está a cargo de otro cajero");}
    private void autorizar(JwtUser actor,Long branch,String permission){if(branch==null||branch<=0)invalido("Sucursal inválida");sucursales.findByIdSucursalAndActivaTrue(branch).orElseThrow(()->noEncontrado("Sucursal inexistente o inactiva"));if(!permite(actor,branch,permission))prohibido();}
    private boolean permite(JwtUser actor,Long branch,String permission){return acceso.permisos(actor.userId(),branch).contains(permission);}
    private Caja dto(SesionCaja s){BigDecimal expected=s.getEstado().equals("ABIERTA")?s.getFondoInicial().add(movimientos.balance(s.getIdSesionCaja())):s.getEfectivoEsperadoCierre();return new Caja(s.getIdSesionCaja(),s.getEstado(),s.getIdResponsable(),s.getIdActorApertura(),s.getIdActorCierre(),s.getFondoInicial(),s.getIdSesionCajaOrigen(),s.getDiferenciaFondoAnterior(),expected,s.getEfectivoContadoCierre(),s.getDiferenciaCierre(),s.getFechaApertura(),s.getFechaCierre(),s.getMotivoCierre());}
    private Movimiento dto(MovimientoCaja m){return new Movimiento(m.getIdMovimientoCaja(),m.getTipo(),m.getMonto(),m.getReferencia(),m.getFechaCreacion());}
    private Categoria dto(CategoriaGasto c){return new Categoria(c.getIdCategoriaGasto(),c.getNombre(),c.isActiva());}
    private CajaDto.Gasto dto(res.restaurante.restaurante.caja.entidad.Gasto g){return new CajaDto.Gasto(g.getIdGasto(),g.getDescripcion(),g.getMonto(),g.getMetodoPago(),g.getEstado(),g.getIdCategoriaGasto(),g.getIdProveedor(),g.getFechaComprobante(),g.getFechaCreacion(),List.of());}
    private void dinero(BigDecimal amount,boolean positive){validarDinero(amount,positive);}
    static void validarDinero(BigDecimal amount,boolean positive){if(amount==null||(positive?amount.signum()<=0:amount.signum()<0)||amount.scale()>2||amount.precision()>18)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Monto inválido; use hasta dos decimales");}
    static BigDecimal calcularDiferencia(BigDecimal expected,BigDecimal counted){return counted.subtract(expected).setScale(2);}
    static BigDecimal calcularDiferenciaApertura(BigDecimal counted,BigDecimal pending){return counted.subtract(pending).setScale(2);}
    private static BigDecimal decimal(Object value){return value instanceof BigDecimal b?b.setScale(2):new BigDecimal(value.toString()).setScale(2);}
    private String clave(String key){if(key==null||key.isBlank()||key.length()>res.restaurante.restaurante.config.api.IdempotenciaApi.MAX_LONGITUD)invalido("Idempotency-Key inválida");return key.trim();}
    private String texto(String text,int max){if(text==null||text.isBlank()||text.trim().length()>max)invalido("Texto obligatorio inválido");return text.trim();}
    private void prohibido(){throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Permiso insuficiente");}
    private void invalido(String message){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,message);}
    private void conflicto(String message){throw new ResponseStatusException(HttpStatus.CONFLICT,message);}
    private ResponseStatusException conflictoCaja(String message){return new ResponseStatusException(HttpStatus.CONFLICT,message);}
    private ResponseStatusException noEncontrado(String message){return new ResponseStatusException(HttpStatus.NOT_FOUND,message);}
}
