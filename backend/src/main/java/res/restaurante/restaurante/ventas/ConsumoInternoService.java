package res.restaurante.restaurante.ventas;

import java.math.BigDecimal;
import res.restaurante.restaurante.cocina.CocinaService;
import res.restaurante.restaurante.cocina.CocinaDto.Pieza;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import res.restaurante.restaurante.caja.entidad.SesionCaja;
import res.restaurante.restaurante.catalogo.entidad.ProductoCatalogo;
import res.restaurante.restaurante.catalogo.entidad.RecetaVersion;
import res.restaurante.restaurante.catalogo.entidad.VarianteProducto;
import res.restaurante.restaurante.catalogo.repositorio.ComponenteRecetaRepository;
import res.restaurante.restaurante.catalogo.repositorio.ProductoCatalogoRepository;
import res.restaurante.restaurante.catalogo.repositorio.RecetaVersionRepository;
import res.restaurante.restaurante.catalogo.repositorio.VarianteProductoRepository;
import res.restaurante.restaurante.config.security.JwtUser;
import res.restaurante.restaurante.inventario.InventarioDto;
import res.restaurante.restaurante.inventario.InventarioService;
import res.restaurante.restaurante.inventario.repositorio.MovimientoInventarioRepository;
import res.restaurante.restaurante.ventas.entidad.*;
import res.restaurante.restaurante.ventas.repositorio.*;
import static res.restaurante.restaurante.ventas.VentaDto.*;

@Service
@RequiredArgsConstructor
class ConsumoInternoService {
    private final ProductoCatalogoRepository productos;
    private final VarianteProductoRepository variantes;
    private final RecetaVersionRepository recetas;
    private final ComponenteRecetaRepository componentes;
    private final InventarioService inventario;
    private final VentaRepository ventas;
    private final CocinaService cocina;
    private final ConsumoInternoRepository consumosInternos;
    private final MovimientoInventarioRepository movimientosInventario;
    private final OperacionVentaService operacionVentaService;

    VentaDto.ConsumoInterno consumoInterno(JwtUser actor,Long branch,ConsumoSolicitud request,String key){
        return registrarConsumo(actor,branch,request,key,"");
    }

    List<VentaDto.ConsumoInterno> consumoPedido(JwtUser actor,Long branch,List<ConsumoSolicitud> solicitudes,String key){
        operacionVentaService.autorizar(actor,branch,"ventas.cobrar");
        validarConsumos(solicitudes);
        String k=operacionVentaService.clave(key);
        if(k.length()>100)operacionVentaService.invalido("La clave supera los 100 caracteres");
        String grupo=operacionVentaService.huella(actor.userId()+"|"+solicitudes);
        List<VentaDto.ConsumoInterno> resultado=new ArrayList<>();
        for(int i=0;i<solicitudes.size();i++){
            String claveLinea="pedido-consumo-"+operacionVentaService.huella(k+"|"+i);
            resultado.add(registrarConsumo(actor,branch,solicitudes.get(i),claveLinea,grupo));
        }
        return resultado;
    }

    void validarConsumos(List<ConsumoSolicitud> solicitudes){
        if(solicitudes==null || solicitudes.isEmpty() || solicitudes.size()>100)operacionVentaService.invalido("Indica entre 1 y 100 líneas");
        for(var r:solicitudes)if(r==null || r.tipo()==null || !Set.of("DUENO","PERSONAL","CORTESIA").contains(r.tipo()))
            operacionVentaService.invalido("Tipo de consumo de menú inválido");
    }

    VentaDto.ConsumoInterno registrarConsumo(JwtUser actor,Long branch,ConsumoSolicitud request,String key,String grupo){
        operacionVentaService.autorizar(actor,branch,"ventas.cobrar");if(request==null)operacionVentaService.invalido("Solicitud de consumo obligatoria");
        String type=request.tipo()==null?"":request.tipo().trim().toUpperCase();
        if(!Set.of("PERSONAL","CORTESIA","INSUMO","DUENO").contains(type))operacionVentaService.invalido("Tipo debe ser PERSONAL, DUENO, CORTESIA o INSUMO");
        String beneficiary=operacionVentaService.textoOpcional(request.beneficiario(),120);if((!type.equals("INSUMO")&&(beneficiary==null||beneficiary.isBlank()))||(type.equals("INSUMO")&&beneficiary!=null))operacionVentaService.invalido("Indica el beneficiario de personal, dueño o cortesía. Omítelo para insumos");
        if(request.idProducto()==null||request.idProducto()<=0||request.cantidad()==null||request.cantidad().signum()<=0||request.cantidad().scale()>6||request.cantidad().precision()>18)operacionVentaService.invalido("Producto y cantidad válida obligatorios");
        String reason=request.motivo()==null?"":request.motivo().trim();if(reason.isBlank()||reason.length()>240)operacionVentaService.invalido("Motivo obligatorio, máximo 240 caracteres");
        String idempotency=operacionVentaService.clave(key);String fingerprint=operacionVentaService.huella(grupo+type+"|"+beneficiary+"|"+request.idProducto()+"|"+request.idVarianteProducto()+"|"+request.cantidad().stripTrailingZeros().toPlainString()+"|"+reason);
        consumosInternos.bloquearIdempotencia(branch,idempotency);
        var previous=consumosInternos.findByIdSucursalAndClaveIdempotencia(branch,idempotency);
        if(previous.isPresent()){if(!previous.get().getHuellaContenido().equals(fingerprint))operacionVentaService.conflicto("Idempotency-Key usada con otros datos");return dtoConsumo(previous.get());}
        SesionCaja session=operacionVentaService.sesionAbierta(actor,branch,null);ProductoCatalogo product=productos.findByIdProductoAndIdSucursal(request.idProducto(),branch)
                .filter(p->p.isActivo()&&!p.isArchivado()).orElseThrow(()->operacionVentaService.noEncontrado("Producto inexistente o inactivo"));
        List<Pieza> piezas=new ArrayList<>();
        Long recipeId=null;List<InventarioDto.Movimiento> stockMovements;
        String reference="Consumo interno "+type+" "+idempotency;
        if("INSUMO".equals(product.getTipo())){
            if(request.idVarianteProducto()!=null)operacionVentaService.invalido("Un insumo no admite variante");
            if(!Set.of("INSUMO","MERMA").contains(type))operacionVentaService.invalido("Un insumo solo admite consumo interno tipo INSUMO");
            stockMovements=inventario.registrarConsumoInterno(actor,branch,product.getIdProducto(),new InventarioDto.OperacionSolicitud(request.cantidad(),reference,reason,idempotency));
        }else{
            if(type.equals("INSUMO"))operacionVentaService.invalido("El tipo INSUMO requiere seleccionar un artículo de inventario");
            if(request.idVarianteProducto()==null)operacionVentaService.invalido("Variante obligatoria para productos de menú");
            VarianteProducto variant=variantes.findByIdVarianteProductoAndIdProducto(request.idVarianteProducto(),product.getIdProducto()).filter(VarianteProducto::isActiva).orElseThrow(()->operacionVentaService.noEncontrado("Variante inexistente o inactiva"));
            RecetaVersion recipe=recetas.findFirstByIdProductoAndIdVarianteProductoOrderByNumeroVersionDesc(product.getIdProducto(),variant.getIdVarianteProducto())
                    .or(()->recetas.findFirstByIdProductoAndIdVarianteProductoOrderByNumeroVersionDesc(product.getIdProducto(),null)).orElse(null);
            var composicion=cocina.componentes(branch,variant.getIdVarianteProducto());
            if(composicion.isEmpty() && recipe==null)throw operacionVentaService.noEncontrado("El producto no tiene una receta vigente");
            if(!composicion.isEmpty() && request.cantidad().stripTrailingZeros().scale()>0)operacionVentaService.invalido("Indica platos completos");
            for(Pieza p:composicion)piezas.add(new Pieza(p.idProducto(),p.tamano(),p.cantidad().multiply(request.cantidad())));
            recipeId=recipe==null?null:recipe.getIdRecetaVersion();
            stockMovements=new ArrayList<>();
            if(recipeId!=null && composicion.isEmpty()){
                stockMovements=inventario.consumirReceta(actor,branch,product.getIdProducto(),recipeId,request.cantidad(),reference,idempotency);
            }else if(recipeId!=null){
                Map<Long,BigDecimal> pendientes=new java.util.TreeMap<>();
                for(var c:componentes.findAllByIdRecetaVersionOrderByOrdenAsc(recipeId)){
                    if(composicion.stream().noneMatch(p->p.idProducto().equals(c.getIdProductoInsumo())))
                        pendientes.merge(c.getIdProductoInsumo(),c.getCantidad().multiply(request.cantidad()).stripTrailingZeros(),BigDecimal::add);
                }
                for(var e:pendientes.entrySet())stockMovements.addAll(inventario.registrarConsumoInterno(actor,branch,e.getKey(),
                        new InventarioDto.OperacionSolicitud(e.getValue(),reference,reason,idempotency)));
            }
        }
        res.restaurante.restaurante.ventas.entidad.ConsumoInterno consumption=consumosInternos.saveAndFlush(new res.restaurante.restaurante.ventas.entidad.ConsumoInterno(branch,session.getIdSesionCaja(),actor.userId(),type,beneficiary,reason,
                product.getIdProducto(),request.idVarianteProducto(),recipeId,request.cantidad(),reference,idempotency,fingerprint));
        cocina.despachar(actor,branch,session.getIdSesionCaja(),null,consumption.getIdConsumoInterno(),beneficiary,
                "SALON",false,piezas,null,false);
        for(InventarioDto.Movimiento movement:stockMovements)movimientosInventario.findById(movement.idMovimientoInventario()).ifPresent(m->m.asociarConsumoInterno(consumption.getIdConsumoInterno()));
        return dtoConsumo(consumption);
    }

    VentaDto.ConsumoInterno consultarConsumo(JwtUser actor,Long branch,Long idConsumo){
        operacionVentaService.autorizar(actor,branch,"ventas.consultar");return dtoConsumo(consumosInternos.findByIdConsumoInternoAndIdSucursal(idConsumo,branch)
                .orElseThrow(()->operacionVentaService.noEncontrado("Consumo interno inexistente")));
    }

    VentaDto.ConsumoInterno dtoConsumo(res.restaurante.restaurante.ventas.entidad.ConsumoInterno record){
        List<Long> ids=movimientosInventario.findIdsByIdConsumoInterno(record.getIdConsumoInterno());
        return new VentaDto.ConsumoInterno(record.getIdConsumoInterno(),record.getTipo(),record.getBeneficiario(),record.getMotivo(),record.getIdProducto(),
                record.getIdVarianteProducto(),record.getIdRecetaVersion(),record.getCantidad(),record.getFechaConsumo(),ids);
    }
}
