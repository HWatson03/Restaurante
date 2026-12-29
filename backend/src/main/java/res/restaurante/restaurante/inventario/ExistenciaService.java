package res.restaurante.restaurante.inventario;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.acceso.AccesoService;
import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.catalogo.entidad.ProductoCatalogo;
import res.restaurante.restaurante.catalogo.entidad.UnidadMedida;
import res.restaurante.restaurante.catalogo.repositorio.ProductoCatalogoRepository;
import res.restaurante.restaurante.catalogo.repositorio.UnidadMedidaRepository;
import res.restaurante.restaurante.config.security.JwtUser;
import res.restaurante.restaurante.inventario.entidad.*;
import res.restaurante.restaurante.inventario.repositorio.*;

import static res.restaurante.restaurante.inventario.InventarioDto.*;

@Service
@RequiredArgsConstructor
class ExistenciaService {
    private final AccesoService acceso;
    private final SucursalRepository sucursales;
    private final ProductoCatalogoRepository productos;
    private final UnidadMedidaRepository unidades;
    private final LoteInventarioRepository lotes;
    private final MovimientoInventarioRepository movimientos;
    private final ReservaInventarioRepository reservas;
    private final DetalleConteoInventarioRepository detalles;

    List<Movimiento> consumir(JwtUser actor,Long branch,Long product,OperacionSolicitud req,String type) {
        ProductoCatalogo p=insumo(branch,product); validarCantidad(p,req.cantidad()); String key=clave(req.claveIdempotencia());
        lotes.bloquearArticulo(branch,product);
        List<MovimientoInventario> replay=movimientos.findAllByIdSucursalAndIdProductoAndClaveIdempotenciaOrderByIdMovimientoInventario(branch,product,key);
        if(!replay.isEmpty()) return validarReintento(replay,type,req.cantidad(),req.referencia(),req.motivo());
        asegurarSinConteo(branch,product); vencerReservas(branch,product);
        Saldo saldo=saldoInterno(branch,product); if(saldo.disponible().compareTo(req.cantidad())<0) conflicto("Stock disponible insuficiente");
        return retirar(actor,branch,product,req.cantidad(),type,texto(req.referencia(),160,"Referencia"),
                textoOpcional(req.motivo(),240),key);
    }

    List<Movimiento> retirar(JwtUser actor,Long branch,Long product,BigDecimal cantidad,String type,
            String reference,String reason,String key) {
        List<LoteInventario> eligible=lotes.lotesDisponiblesParaActualizar(branch,product,hoy());
        BigDecimal total=eligible.stream().map(LoteInventario::getCantidadRestante).reduce(BigDecimal.ZERO,BigDecimal::add);
        if(total.compareTo(cantidad)<0) conflicto("Stock vigente insuficiente; no se consumen lotes vencidos");
        BigDecimal left=cantidad; List<Movimiento> out=new ArrayList<>();
        for(LoteInventario lote:eligible) {
            if(left.signum()==0) break; BigDecimal take=lote.getCantidadRestante().min(left);
            lote.consumir(take); left=left.subtract(take);
            out.add(dto(movimientos.save(new MovimientoInventario(branch,product,lote.getIdLoteInventario(),type,take,reference,reason,key,null))));
        }
        return List.copyOf(out);
    }

    void vencerReservas(Long branch,Long product) {
        reservas.findAllByIdSucursalAndIdProductoAndEstadoAndFechaExpiracionLessThanEqual(branch,product,"ACTIVA",Instant.now()).forEach(r->r.transicionar("VENCIDA"));
    }

    Saldo saldoInterno(Long branch,Long product) {
        BigDecimal physical=nz(lotes.saldoFisico(branch,product));
        BigDecimal expired=nz(lotes.saldoVencido(branch,product,hoy()));
        BigDecimal reserved=nz(reservas.cantidadActiva(branch,product,Instant.now())); BigDecimal usable=nz(lotes.saldoVigente(branch,product,hoy()));
        return new Saldo(branch,product,physical,reserved,usable.subtract(reserved).max(BigDecimal.ZERO),expired);
    }

    void asegurarSinConteo(Long branch,Long product){if(detalles.articuloEnConteoAbierto(branch,product)>0)conflicto("El artículo está pausado por un conteo físico abierto");}

    ProductoCatalogo insumo(Long branch,Long product){
        ProductoCatalogo p=productos.findByIdProductoAndIdSucursal(product,branch).filter(x->x.isActivo()&&!x.isArchivado())
                .orElseThrow(()->noEncontrado("Artículo inexistente en esta sucursal"));
        if(!Set.of("INSUMO","PRODUCTO").contains(p.getTipo())||p.getIdUnidadBase()==null) invalido("Solo se controla inventario para insumos o productos vendibles con unidad base");
        return p;
    }

    void validarCantidad(ProductoCatalogo p,BigDecimal q){
        if(q==null||q.signum()<=0||q.precision()>18||q.stripTrailingZeros().scale()>unidad(p.getIdUnidadBase()).getEscala()) invalido("Cantidad inválida para la precisión de la unidad base");
    }

    void validarCantidadNoNegativa(ProductoCatalogo p,BigDecimal q){
        if(q==null||q.signum()<0||q.precision()>18||q.stripTrailingZeros().scale()>unidad(p.getIdUnidadBase()).getEscala()) invalido("Cantidad contada inválida para la precisión de la unidad base");
    }

    UnidadMedida unidad(Long id){return unidades.findById(id).orElseThrow(()->noEncontrado("Unidad inexistente"));}

    void autorizar(JwtUser actor,Long branch,String permission){
        if(branch==null||branch<=0)invalido("Sucursal inválida");
        sucursales.findByIdSucursalAndActivaTrue(branch).orElseThrow(()->noEncontrado("Sucursal inexistente o inactiva"));
        if(!acceso.permisos(actor.userId(),branch).contains(permission))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Permiso insuficiente para la sucursal indicada");
    }

    Movimiento dto(MovimientoInventario m){return new Movimiento(m.getIdMovimientoInventario(),m.getIdProducto(),m.getIdLoteInventario(),m.getTipo(),m.getCantidad(),m.getReferencia(),m.getMotivo(),m.getFechaCreacion());}

    List<Movimiento> validarReintento(List<MovimientoInventario> previous,String type,BigDecimal amount,String reference,String reason){
        BigDecimal total=previous.stream().map(MovimientoInventario::getCantidad).reduce(BigDecimal.ZERO,BigDecimal::add);
        if(previous.stream().anyMatch(m->!m.getTipo().equals(type)||!java.util.Objects.equals(m.getReferencia(),reference==null?null:reference.trim())
                ||!java.util.Objects.equals(m.getMotivo(),textoOpcional(reason,240)))||total.compareTo(amount)!=0)
            conflicto("La Idempotency-Key ya se usó con otro contenido");
        return previous.stream().map(this::dto).toList();
    }

    String clave(String s){return texto(s,100,"Clave de idempotencia");}

    LocalDate hoy(){return LocalDate.now(java.time.ZoneId.of("America/La_Paz"));}

    String texto(String s,int max,String label){if(s==null||s.isBlank()||s.trim().length()>max)invalido(label+" inválida");return s.trim();}

    String textoOpcional(String s,int max){if(s==null||s.isBlank())return null;if(s.trim().length()>max)invalido("Texto excede longitud máxima");return s.trim();}

    BigDecimal nz(BigDecimal b){return b==null?BigDecimal.ZERO:b;}

    static void invalido(String m){throw new ResponseStatusException(HttpStatus.BAD_REQUEST,m);}

    static void conflicto(String m){throw new ResponseStatusException(HttpStatus.CONFLICT,m);}

    static ResponseStatusException noEncontrado(String m){return new ResponseStatusException(HttpStatus.NOT_FOUND,m);}
}
