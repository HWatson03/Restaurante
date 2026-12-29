package res.restaurante.restaurante.ventas;

import java.math.BigDecimal;
import res.restaurante.restaurante.cocina.CocinaService;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.caja.entidad.SesionCaja;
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
import res.restaurante.restaurante.ventas.entidad.*;
import res.restaurante.restaurante.ventas.repositorio.*;
import static res.restaurante.restaurante.ventas.VentaDto.*;

@Service
@RequiredArgsConstructor
class PedidoService {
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
    private final CocinaService cocina;
    private final OperacionVentaService operacionVentaService;

    private static final long MINUTOS_RESERVA=10;

    Pedido crear(JwtUser actor,Long branch,PedidoSolicitud request,String key){
        operacionVentaService.autorizar(actor,branch,"ventas.cobrar");if(request==null)operacionVentaService.invalido("Solicitud de pedido obligatoria");String k=operacionVentaService.clave(key);String channel=canal(request.canal());
        String requestHash=operacionVentaService.huella(channel+"|"+canonicalLines(request.lineas()));
        pedidos.bloquearIdempotencia(branch,k);
        var prior=pedidos.findByIdSucursalAndClaveIdempotencia(branch,k);
        if(prior.isPresent()){
            if(!prior.get().getHuellaCreacion().equals(requestHash))operacionVentaService.conflicto("Idempotency-Key usada con otros datos");
            if(!prior.get().getIdUsuario().equals(actor.userId()))operacionVentaService.prohibido();
            if(prior.get().getEstado().equals("BORRADOR")&&!prior.get().getFechaExpiracionReserva().isAfter(Instant.now())){
                operacionVentaService.sesionAbierta(actor,branch,prior.get().getIdSesionCaja());
                renovarReservasDePedido(actor,prior.get());
            }
            return dtoPedido(prior.get());
        }
        SesionCaja session=operacionVentaService.sesionAbierta(actor,branch,null);
        PedidoBorrador order=pedidos.saveAndFlush(new PedidoBorrador(branch,session.getIdSesionCaja(),actor.userId(),channel,k,
                requestHash,Instant.now().plusSeconds(MINUTOS_RESERVA*60)));
        List<LineaPreparada> prepared=prepararLineas(branch,channel,request.lineas(),List.of());
        reemplazarLineasYReservas(actor,order,prepared,1);
        BigDecimal total=prepared.stream().map(p->p.linea().getImporteTotal()).reduce(BigDecimal.ZERO,BigDecimal::add).setScale(2);
        order.actualizar(total,Instant.now().plusSeconds(MINUTOS_RESERVA*60));
        return dtoPedido(order);
    }

    Pedido editar(JwtUser actor,Long branch,Long orderId,PedidoSolicitud request,String key){
        operacionVentaService.autorizar(actor,branch,"ventas.cobrar");String k=operacionVentaService.clave(key);
        pedidos.bloquearOperacion(orderId,branch);
        PedidoBorrador order=pedidos.bloquear(orderId,branch).orElseThrow(()->operacionVentaService.noEncontrado("Borrador inexistente"));
        validarEditable(actor,branch,order);
        if(request==null)operacionVentaService.invalido("Solicitud de edición obligatoria");
        String fingerprint=operacionVentaService.huella(canonicalLines(request.lineas()));
        operaciones.bloquearIdempotencia(branch,k);
        var anyPrior=operaciones.findByIdSucursalAndClaveIdempotencia(branch,k);
        if(anyPrior.isPresent()&&!anyPrior.get().getIdPedido().equals(orderId))operacionVentaService.conflicto("Idempotency-Key ya usada en otro pedido");
        var prior=operaciones.findByIdSucursalAndClaveIdempotenciaAndIdPedido(branch,k,orderId);
        if(prior.isPresent()){
            if(!prior.get().getIdPedido().equals(orderId)||!prior.get().getHuellaContenido().equals(fingerprint))operacionVentaService.conflicto("Idempotency-Key usada con otros datos");
            return dtoPedido(order);
        }
        operacionVentaService.sesionAbierta(actor,branch,order.getIdSesionCaja());
        List<PedidoLinea> previous=lineas.findAllByIdPedidoOrderByIdPedidoLineaAsc(orderId);
        List<LineaPreparada> prepared=prepararLineas(branch,order.getCanal(),request.lineas(),previous);
        int revision=order.getRevisionBorrador()+1;
        reemplazarLineasYReservas(actor,order,prepared,revision);
        BigDecimal total=prepared.stream().map(p->p.linea().getImporteTotal()).reduce(BigDecimal.ZERO,BigDecimal::add).setScale(2);
        order.actualizar(total,Instant.now().plusSeconds(MINUTOS_RESERVA*60));
        operaciones.save(new PedidoOperacion(branch,orderId,k,fingerprint));
        return dtoPedido(order);
    }

    Pedido pedido(JwtUser actor,Long branch,Long orderId){
        operacionVentaService.autorizar(actor,branch,"ventas.consultar");return dtoPedido(pedidos.findByIdPedidoAndIdSucursal(orderId,branch).orElseThrow(()->operacionVentaService.noEncontrado("Pedido inexistente")));
    }

    List<LineaPreparada> prepararLineas(Long branch,String channel,List<LineaSolicitud> requested,List<PedidoLinea> previous){
        if(requested==null||requested.isEmpty()||requested.size()>100)operacionVentaService.invalido("El pedido debe incluir entre 1 y 100 líneas");
        Map<String,PedidoLinea> old=new HashMap<>();for(PedidoLinea item:previous)old.put(item.getIdProducto()+":"+item.getIdVarianteProducto(),item);
        Set<String> unique=new HashSet<>();List<LineaPreparada> out=new ArrayList<>();
        for(LineaSolicitud item:requested){
            if(item==null||item.idProducto()==null||item.idVarianteProducto()==null||item.cantidad()==null||item.cantidad().signum()<=0||item.cantidad().scale()>6||item.cantidad().precision()>18)operacionVentaService.invalido("Producto, variante y cantidad positiva válidos son obligatorios");
            String key=item.idProducto()+":"+item.idVarianteProducto();if(!unique.add(key))operacionVentaService.invalido("No repitas productos y variantes en líneas separadas");
            catalogo.validarDisponibleParaVenta(branch,item.idProducto(),item.idVarianteProducto());
            ProductoCatalogo product=productos.findByIdProductoAndIdSucursal(item.idProducto(),branch).orElseThrow(()->operacionVentaService.noEncontrado("Producto inexistente"));
            if("INSUMO".equals(product.getTipo()))operacionVentaService.invalido("Los insumos no se venden como líneas de pedido");
            if(!product.isActivo()||product.isArchivado())operacionVentaService.invalido("Producto inactivo");
            VarianteProducto variant=variantes.findByIdVarianteProductoAndIdProducto(item.idVarianteProducto(),item.idProducto()).filter(VarianteProducto::isActiva).orElseThrow(()->operacionVentaService.noEncontrado("Variante inexistente o inactiva"));
            PedidoLinea prior=old.get(key);BigDecimal price;Long recipeId;
            if(prior!=null){price=prior.getPrecioUnitario();recipeId=prior.getIdRecetaVersion();}
            else{
                PrecioVariante priceRow=precios.findFirstByIdVarianteProductoAndCanalAndVigenteHastaIsNull(item.idVarianteProducto(),channel).orElseThrow(()->operacionVentaService.noEncontrado("El producto no tiene precio vigente para el canal"));
                price=priceRow.getImporte();
                RecetaVersion recipe=recetas.findFirstByIdProductoAndIdVarianteProductoOrderByNumeroVersionDesc(item.idProducto(),item.idVarianteProducto())
                        .or(()->recetas.findFirstByIdProductoAndIdVarianteProductoOrderByNumeroVersionDesc(item.idProducto(),null)).orElse(null);
                recipeId=recipe==null?null:recipe.getIdRecetaVersion();
            }
            if("PRODUCTO".equals(product.getTipo())&&recipeId==null&&product.getIdUnidadBase()==null)
                operacionVentaService.invalido("Un producto vendido directamente de inventario requiere unidad base para controlar existencias");
            BigDecimal amount=price.multiply(item.cantidad()).setScale(2,RoundingMode.HALF_UP);
            out.add(new LineaPreparada(item,new PedidoLinea(0L,product.getIdProducto(),variant.getIdVarianteProducto(),product.getNombre(),variant.getNombre(),item.cantidad(),price,amount,recipeId)));
        }
        return List.copyOf(out);
    }

    void reemplazarLineasYReservas(JwtUser actor,PedidoBorrador order,List<LineaPreparada> prepared,int revision){
        for(PedidoReserva previous:reservasPedido.findAllByIdPedidoOrderByIdProductoAsc(order.getIdPedido()))
            try{inventario.liberarReserva(actor,order.getIdSucursal(),previous.getIdReservaInventario());}
            catch(ResponseStatusException failure){if(failure.getStatusCode()!=HttpStatus.NOT_FOUND)throw failure;}
        reservasPedido.deleteAllByIdPedido(order.getIdPedido());reservasPedido.flush();
        lineas.deleteAllByIdPedido(order.getIdPedido());lineas.flush();
        BigDecimal total=BigDecimal.ZERO;
        for(LineaPreparada row:prepared){PedidoLinea line=row.linea();PedidoLinea saved=lineas.save(new PedidoLinea(order.getIdPedido(),line.getIdProducto(),line.getIdVarianteProducto(),line.getNombreProducto(),line.getNombreVariante(),line.getCantidad(),line.getPrecioUnitario(),line.getImporteTotal(),line.getIdRecetaVersion()));total=total.add(saved.getImporteTotal());}
        Map<Long,BigDecimal> requirements=new HashMap<>();
        for(LineaPreparada row:prepared){Long recipeId=row.linea().getIdRecetaVersion();
            var composicion=cocina.componentes(order.getIdSucursal(),row.linea().getIdVarianteProducto());
            if(!composicion.isEmpty() && row.request().cantidad().stripTrailingZeros().scale()>0)operacionVentaService.invalido("Indica platos completos");
            if(recipeId==null){
                if(!composicion.isEmpty())continue;
                ProductoCatalogo item=productos.findByIdProductoAndIdSucursal(row.linea().getIdProducto(),order.getIdSucursal()).orElseThrow();
                if(Set.of("INSUMO","PRODUCTO").contains(item.getTipo())&&item.getIdUnidadBase()!=null)requirements.merge(item.getIdProducto(),row.request().cantidad(),BigDecimal::add);
                continue;
            }
            for(ComponenteReceta component:componentes.findAllByIdRecetaVersionOrderByOrdenAsc(recipeId)){
                if(composicion.stream().anyMatch(p->p.idProducto().equals(component.getIdProductoInsumo())))continue;
                BigDecimal need=component.getCantidad().multiply(row.request().cantidad()).stripTrailingZeros();
                if(need.scale()>6||need.precision()>18)operacionVentaService.invalido("El consumo calculado supera la precisión admitida del inventario");
                requirements.merge(component.getIdProductoInsumo(),need,BigDecimal::add);
            }
        }
        for(var requirement:requirements.entrySet()){
            ProductoCatalogo ingredient=productos.findByIdProductoAndIdSucursal(requirement.getKey(),order.getIdSucursal()).orElseThrow();
            if(ingredient.getIdUnidadBase()==null)operacionVentaService.invalido("El insumo reservado no tiene unidad base");
            int scale=unidades.findById(ingredient.getIdUnidadBase()).map(UnidadMedida::getEscala).orElseThrow(()->operacionVentaService.noEncontrado("Unidad base del insumo inexistente"));
            if(requirement.getValue().stripTrailingZeros().scale()>scale)operacionVentaService.invalido("La cantidad calculada supera la precisión de la unidad base del insumo");
        }
        for(var need:requirements.entrySet()){
            String reservationKey="pedido-"+order.getIdPedido()+"-r"+revision+"-"+need.getKey();
            InventarioDto.Reserva reserved=inventario.reservar(actor,order.getIdSucursal(),need.getKey(),
                    new InventarioDto.ReservaSolicitud(need.getValue(),"Pedido #"+order.getIdPedido(),reservationKey));
            reservasPedido.save(new PedidoReserva(order.getIdPedido(),need.getKey(),reserved.idReservaInventario(),need.getValue(),revision));
        }
        reservasPedido.flush();
    }

    void renovarReservasDePedido(JwtUser actor,PedidoBorrador order){
        if(!order.getEstado().equals("BORRADOR"))return;
        List<PedidoLinea> saved=lineas.findAllByIdPedidoOrderByIdPedidoLineaAsc(order.getIdPedido());
        List<LineaPreparada> prepared=saved.stream().map(line->new LineaPreparada(
                new LineaSolicitud(line.getIdProducto(),line.getIdVarianteProducto(),line.getCantidad()),line)).toList();
        reemplazarLineasYReservas(actor,order,prepared,order.getRevisionBorrador()+1);
        order.renovarReservas(Instant.now().plusSeconds(MINUTOS_RESERVA*60));
    }

    Pedido dtoPedido(PedidoBorrador order){
        List<Linea> items=lineas.findAllByIdPedidoOrderByIdPedidoLineaAsc(order.getIdPedido()).stream().map(l->new Linea(l.getIdProducto(),l.getIdVarianteProducto(),l.getNombreProducto(),l.getNombreVariante(),l.getCantidad(),l.getPrecioUnitario(),l.getImporteTotal(),l.getIdRecetaVersion())).toList();
        List<Reserva> reserved=reservasPedido.findAllByIdPedidoOrderByIdProductoAsc(order.getIdPedido()).stream().map(r->{
            ReservaInventario current=reservasInventario.findById(r.getIdReservaInventario()).orElseThrow();return new Reserva(r.getIdProducto(),r.getCantidad(),current.getFechaExpiracion());}).toList();
        return new Pedido(order.getIdPedido(),order.getEstado(),order.getCanal(),order.getImporteTotal(),order.getFechaExpiracionReserva(),items,reserved);
    }

    void validarEditable(JwtUser actor,Long branch,PedidoBorrador order){
        if(!order.getIdUsuario().equals(actor.userId()))operacionVentaService.prohibido();
        if(!order.getEstado().equals("BORRADOR"))operacionVentaService.conflicto("El pedido ya no se puede editar ni cobrar");
    }

    String canonicalLines(List<LineaSolicitud> lines){if(lines==null)return "";return lines.stream().map(l->l==null?"null":String.valueOf(l.idProducto())+":"+l.idVarianteProducto()+":"+(l.cantidad()==null?"null":l.cantidad().stripTrailingZeros().toPlainString())).reduce((a,b)->a+";"+b).orElse("");}

    String canal(String value){String channel=value==null?"":value.trim().toUpperCase();if(!Set.of("SALON","DELIVERY").contains(channel))operacionVentaService.invalido("Canal debe ser SALON o DELIVERY");return channel;}

    record LineaPreparada(LineaSolicitud request,PedidoLinea linea){}
}
