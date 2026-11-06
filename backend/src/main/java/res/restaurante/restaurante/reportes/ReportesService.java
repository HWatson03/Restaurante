package res.restaurante.restaurante.reportes;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import res.restaurante.restaurante.acceso.AccesoService;
import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.catalogo.repositorio.ProductoCatalogoRepository;
import res.restaurante.restaurante.config.security.JwtUser;
import res.restaurante.restaurante.reportes.repositorio.ReporteRepository;
import static res.restaurante.restaurante.reportes.ReportesDto.*;

@Service
public class ReportesService {
    private static final ZoneId ZONA=ZoneId.of("America/La_Paz");
    private final ReporteRepository repositorio; private final AccesoService acceso; private final SucursalRepository sucursales;
    private final ProductoCatalogoRepository productos;
    public ReportesService(ReporteRepository repositorio,AccesoService acceso,SucursalRepository sucursales,ProductoCatalogoRepository productos){this.repositorio=repositorio;this.acceso=acceso;this.sucursales=sucursales;this.productos=productos;}

    @Transactional(readOnly=true)
    public Informe<VentaDia> ventas(JwtUser actor,Filtro filtro){validar(actor,filtro,"reportes.consultar");
        List<VentaDia> filas=repositorio.ventas(filtro.idSucursal(),filtro.desde(),filtro.hasta(),filtro.idSesionCaja(),filtro.idResponsable()).stream().map(v->new VentaDia(v.getFechaOperativa(),v.getIdSesionCaja(),v.getCantidadVentas(),cero(v.getBruto()),cero(v.getDevuelto()),cero(v.getNeto()),cero(v.getEfectivo()),cero(v.getQr()),cero(v.getReembolsado()))).toList();
        return new Informe<>(Instant.now(),actor.userId(),filtro,filas);}
    @Transactional(readOnly=true)
    public Informe<PagoMetodo> pagos(JwtUser actor,Filtro filtro){validar(actor,filtro,"reportes.consultar");return new Informe<>(Instant.now(),actor.userId(),filtro,repositorio.pagos(filtro.idSucursal(),filtro.desde(),filtro.hasta(),filtro.idSesionCaja(),filtro.idResponsable()).stream().map(p->new PagoMetodo(p.getMetodo(),cero(p.getMonto()))).toList());}
    @Transactional(readOnly=true)
    public Informe<CajaVista> cajas(JwtUser actor,Filtro filtro){validar(actor,filtro,"reportes.consultar");var filas=repositorio.cajas(filtro.idSucursal(),filtro.desde(),filtro.hasta(),filtro.idSesionCaja(),filtro.idResponsable()).stream().map(c->new CajaVista(c.getIdSesionCaja(),c.getIdResponsable(),c.getApertura(),c.getCierre(),cero(c.getFondoInicial()),cero(c.getEsperado()),cero(c.getContado()),cero(c.getDiferencia()),cero(c.getVentasEfectivo()),cero(c.getDevoluciones()),cero(c.getGastos()),cero(c.getRetiros()))).toList();return new Informe<>(Instant.now(),actor.userId(),filtro,filas);}
    @Transactional(readOnly=true)
    public Informe<GastoVista> gastos(JwtUser actor,Filtro filtro){validar(actor,filtro,"reportes.consultar");Instant from=filtro.desde().atStartOfDay(ZONA).toInstant(),to=filtro.hasta().plusDays(1).atStartOfDay(ZONA).toInstant();return new Informe<>(Instant.now(),actor.userId(),filtro,repositorio.gastos(filtro.idSucursal(),from,to,filtro.idSesionCaja(),filtro.idResponsable()).stream().map(g->new GastoVista(g.getFechaCreacion(),g.getIdSesionCaja(),g.getIdSucursal(),g.getDescripcion(),g.getEstado(),g.getMetodoPago(),g.getMonto())).toList());}
    @Transactional(readOnly=true)
    public Informe<ConsumoVista> consumos(JwtUser actor,Filtro filtro){validar(actor,filtro,"reportes.consultar");Instant from=filtro.desde().atStartOfDay(ZONA).toInstant(),to=filtro.hasta().plusDays(1).atStartOfDay(ZONA).toInstant();var filas=repositorio.consumos(filtro.idSucursal(),from,to,filtro.idSesionCaja(),filtro.idResponsable()).stream().map(c->{var p=productos.findById(c.getIdProducto()).orElseThrow();return new ConsumoVista(c.getFechaConsumo(),c.getIdSesionCaja(),c.getIdProducto(),p.getNombre(),c.getTipo(),c.getCantidad(),p.getIdUnidadBase()==null?null:Long.toString(p.getIdUnidadBase()),c.getReferencia());}).toList();return new Informe<>(Instant.now(),actor.userId(),filtro,filas);}
    @Transactional(readOnly=true)
    public Informe<ConsumoRecetaVista> consumoPorPlato(JwtUser actor,Filtro filtro){validar(actor,filtro,"reportes.consultar");var filas=repositorio.consumoRecetas(filtro.idSucursal(),filtro.desde(),filtro.hasta(),filtro.idSesionCaja(),filtro.idResponsable()).stream().map(c->new ConsumoRecetaVista(c.getFechaOperativa(),c.getIdSesionCaja(),c.getPlato(),c.getInsumo(),c.getCantidad(),c.getReferencia())).toList();return new Informe<>(Instant.now(),actor.userId(),filtro,filas);}
    @Transactional(readOnly=true)
    public Informe<Existencia> existencia(JwtUser actor,Filtro filtro,Long idProducto){validar(actor,filtro,"reportes.consultar");Instant from=filtro.desde().atStartOfDay(ZONA).toInstant(),to=filtro.hasta().plusDays(1).atStartOfDay(ZONA).toInstant();var filas=repositorio.existencia(filtro.idSucursal(),idProducto,from,to).stream().map(e->new Existencia(e.getIdProducto(),e.getProducto(),cero(e.getInicial()),cero(e.getEntradas()),cero(e.getSalidas()),cero(e.getFinal()))).toList();return new Informe<>(Instant.now(),actor.userId(),filtro,filas);}
    public void validarExportacion(JwtUser actor,Filtro filtro){validar(actor,filtro,"reportes.exportar");}
    @Transactional(readOnly=true)
    public ConsolidadoVentas consolidarVentas(JwtUser actor,List<Long> branches,LocalDate from,LocalDate to){if(branches==null||branches.isEmpty()||branches.size()>100||new java.util.HashSet<>(branches).size()!=branches.size())throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Selecciona entre 1 y 100 sucursales distintas");long count=0;BigDecimal gross=BigDecimal.ZERO,refund=BigDecimal.ZERO,net=BigDecimal.ZERO,cash=BigDecimal.ZERO,qr=BigDecimal.ZERO,reimbursed=BigDecimal.ZERO;for(Long branch:branches){Filtro filter=new Filtro(branch,from,to,null,null);validar(actor,filter,"reportes.consolidar");for(var row:repositorio.ventas(branch,from,to,null,null)){count+=row.getCantidadVentas();gross=gross.add(cero(row.getBruto()));refund=refund.add(cero(row.getDevuelto()));net=net.add(cero(row.getNeto()));cash=cash.add(cero(row.getEfectivo()));qr=qr.add(cero(row.getQr()));reimbursed=reimbursed.add(cero(row.getReembolsado()));}}return new ConsolidadoVentas(Instant.now(),actor.userId(),List.copyOf(branches),from,to,count,gross,refund,net,cash,qr,reimbursed);}
    public void validarHistorico(JwtUser actor,Filtro filtro){if(filtro.desde().isBefore(LocalDate.now(ZONA).minusYears(1)))validar(actor,filtro,"reportes.historicos");else validar(actor,filtro,"reportes.consultar");}
    private void validar(JwtUser actor,Filtro filtro,String permiso){if(filtro==null||filtro.idSucursal()==null||filtro.desde()==null||filtro.hasta()==null||filtro.desde().isAfter(filtro.hasta())||filtro.hasta().isAfter(LocalDate.now(ZONA).plusDays(1))||filtro.desde().isBefore(LocalDate.of(2000,1,1))||filtro.hasta().toEpochDay()-filtro.desde().toEpochDay()>3660)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Filtro de reporte inválido");if(sucursales.findByIdSucursalAndActivaTrue(filtro.idSucursal()).isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Sucursal no encontrada");var permissions=acceso.permisos(actor.userId(),filtro.idSucursal());if(!permissions.contains(permiso))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Permiso insuficiente");if(filtro.desde().isBefore(LocalDate.now(ZONA).minusYears(1))&&!permissions.contains("reportes.historicos"))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Se requiere permiso para consultar históricos");}
    private static BigDecimal cero(BigDecimal value){return value==null?BigDecimal.ZERO:value;}
}
