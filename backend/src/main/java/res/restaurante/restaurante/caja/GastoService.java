package res.restaurante.restaurante.caja;

import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import res.restaurante.restaurante.caja.entidad.*;
import res.restaurante.restaurante.caja.repositorio.*;
import res.restaurante.restaurante.inventario.InventarioService;
import res.restaurante.restaurante.config.security.JwtUser;
import static res.restaurante.restaurante.caja.CajaDto.*;

@Service
@RequiredArgsConstructor
class GastoService {
    private final SesionCajaRepository sesiones;
    private final MovimientoCajaRepository movimientos;
    private final CategoriaGastoRepository categorias;
    private final GastoRepository gastos;
    private final ProveedorCajaRepository proveedores;
    private final InventarioService inventario;
    private final SesionCajaService sesionCajaService;

    Categoria crearCategoria(JwtUser actor,Long branch,String name){sesionCajaService.autorizar(actor,branch,"gastos.categorias.administrar");String n=sesionCajaService.texto(name,100);if(categorias.existsByIdSucursalAndNombreIgnoreCase(branch,n))sesionCajaService.conflicto("La categoría ya existe");return dto(categorias.save(new CategoriaGasto(branch,n)));}

    List<Categoria> categorias(JwtUser actor,Long branch){sesionCajaService.autorizar(actor,branch,"gastos.consultar");return categorias.findAllByIdSucursalOrderByNombreAsc(branch).stream().map(this::dto).toList();}

    CajaDto.Gasto gasto(JwtUser actor,Long branch,Long session,GastoRequest r,String key){
        sesionCajaService.autorizar(actor,branch,"gastos.registrar");sesiones.bloquearOperacion(session);SesionCaja s=sesionCajaService.cajaAbierta(branch,session);sesionCajaService.responsable(actor,s);sesionCajaService.dinero(r.monto(),true);
        String k=sesionCajaService.clave(key),description=sesionCajaService.texto(r.descripcion(),240);CategoriaGasto category=categorias.findByIdCategoriaGastoAndIdSucursalAndActivaTrue(r.idCategoria(),branch).orElseThrow(()->sesionCajaService.noEncontrado("Categoría de gasto inexistente"));
        String method=r.metodoPago()==null?"":r.metodoPago();if(!method.equals("EFECTIVO")&&!method.equals("OTRO"))sesionCajaService.invalido("Método de pago debe ser EFECTIVO u OTRO");
        if(r.idProveedor()!=null&&!proveedores.existsByIdProveedorAndIdSucursalAndActivoTrue(r.idProveedor(),branch))sesionCajaService.noEncontrado("Proveedor inexistente en sucursal");
        if(r.idRecepcionInventario()!=null&&r.idProveedor()==null)sesionCajaService.invalido("Una compra vinculada a inventario requiere proveedor");
        if(r.idRecepcionInventario()!=null)inventario.validarRecepcionParaGasto(actor,branch,r.idRecepcionInventario());
        if((r.idProducto()==null)!=(r.cantidadInventario()==null))sesionCajaService.invalido("La entrada de inventario requiere artículo y cantidad juntos");
        if(r.idProducto()!=null&&r.idProveedor()==null)sesionCajaService.invalido("Una compra controlada requiere proveedor");
        var prior=gastos.findByIdSesionCajaAndClaveIdempotencia(session,k);if(prior.isPresent()){res.restaurante.restaurante.caja.entidad.Gasto g=prior.get();if(g.getMonto().compareTo(r.monto())!=0||!g.getDescripcion().equals(description)||!g.getMetodoPago().equals(method)||!g.getIdCategoriaGasto().equals(r.idCategoria())||!java.util.Objects.equals(g.getIdProveedor(),r.idProveedor())||!java.util.Objects.equals(g.getIdRecepcionInventario(),r.idRecepcionInventario())||!java.util.Objects.equals(g.getFechaComprobante(),r.fechaComprobante())||!java.util.Objects.equals(g.getIdProducto(),r.idProducto())||!java.util.Objects.equals(g.getCantidadInventario(),r.cantidadInventario()))sesionCajaService.conflicto("La clave idempotente ya se usó con otro contenido");return dto(g);}
        BigDecimal disponible=s.getFondoInicial().add(movimientos.balance(session));
        if(method.equals("EFECTIVO")&&disponible.compareTo(r.monto())<0)sesionCajaService.conflicto("Efectivo insuficiente en caja. Disponible: "+disponible.setScale(2).toPlainString());
        if(r.idProducto()!=null&&r.idRecepcionInventario()!=null)sesionCajaService.invalido("No envíes la recepción y el artículo: la entrada se generará en esta operación");
        Long inventoryMovementId=r.idRecepcionInventario();
        if(r.idProducto()!=null){var movement=inventario.registrarEntrada(actor,branch,r.idProducto(),new res.restaurante.restaurante.inventario.InventarioDto.LoteSolicitud(r.cantidadInventario(),null,null,description,k),false);inventoryMovementId=movement.idMovimientoInventario();}
        res.restaurante.restaurante.caja.entidad.Gasto g=gastos.saveAndFlush(new res.restaurante.restaurante.caja.entidad.Gasto(branch,session,category.getIdCategoriaGasto(),description,r.monto().setScale(2),method,r.idProveedor(),r.idProducto(),r.cantidadInventario(),r.fechaComprobante(),k));
        if(inventoryMovementId!=null)g.vincularRecepcion(inventoryMovementId);
        if(method.equals("EFECTIVO")){MovimientoCaja movement=movimientos.saveAndFlush(new MovimientoCaja(session,"GASTO",r.monto().setScale(2),description,k));movement.vincularGasto(g.getIdGasto());}
        return dto(g);
    }

    CajaDto.Gasto corregirGasto(JwtUser actor,Long branch,Long id,String reason,String key){
        sesionCajaService.autorizar(actor,branch,"gastos.corregir");res.restaurante.restaurante.caja.entidad.Gasto g=gastos.bloquear(id,branch).orElseThrow(()->sesionCajaService.noEncontrado("Gasto inexistente"));String k=sesionCajaService.clave(key),why=sesionCajaService.texto(reason,240);
        var prior=gastos.findByIdGastoRevertido(id);if(prior.isPresent()){res.restaurante.restaurante.caja.entidad.Gasto replay=prior.get();if(!replay.getClaveIdempotencia().equals(k)||!replay.getDescripcion().equals(why))sesionCajaService.conflicto("El gasto ya fue corregido con otra solicitud");return dto(replay);}
        if(!g.getEstado().equals("REGISTRADO"))sesionCajaService.conflicto("El gasto ya fue corregido");
        SesionCaja destination=sesiones.findByIdSucursalAndIdResponsableAndEstado(branch,actor.userId(),"ABIERTA").orElseThrow(()->sesionCajaService.conflictoCaja("Para corregir un gasto debe haber una caja propia abierta en la sucursal"));
        sesiones.bloquearOperacion(destination.getIdSesionCaja());destination=sesiones.bloquearPorId(destination.getIdSesionCaja(),branch).orElseThrow(()->sesionCajaService.noEncontrado("Sesión inexistente"));
        if(!destination.getEstado().equals("ABIERTA")||!destination.getIdResponsable().equals(actor.userId()))sesionCajaService.conflicto("La caja de corrección ya no está abierta o no pertenece al usuario");
        var duplicateKey=gastos.findByIdSesionCajaAndClaveIdempotencia(destination.getIdSesionCaja(),k);if(duplicateKey.isPresent())sesionCajaService.conflicto("La clave idempotente ya fue usada en esta caja");
        res.restaurante.restaurante.caja.entidad.Gasto reversal=gastos.saveAndFlush(new res.restaurante.restaurante.caja.entidad.Gasto(branch,destination.getIdSesionCaja(),g.getIdCategoriaGasto(),why,g.getMonto(),g.getMetodoPago(),g.getIdProveedor(),g.getIdProducto(),g.getCantidadInventario(),g.getFechaComprobante(),k));reversal.revertir(g.getIdGasto());g.revertir(reversal.getIdGasto());
        if(g.getMetodoPago().equals("EFECTIVO")){MovimientoCaja movement=movimientos.saveAndFlush(new MovimientoCaja(destination.getIdSesionCaja(),"DEPOSITO",g.getMonto(),"Reversión gasto #"+id,k));movement.vincularGasto(reversal.getIdGasto());}
        if(g.getIdRecepcionInventario()!=null)inventario.revertir(actor,branch,g.getIdRecepcionInventario(),"Corrección de gasto #"+id,k);
        return dto(reversal);
    }

    List<CajaDto.Gasto> gastos(JwtUser actor,Long branch){sesionCajaService.autorizar(actor,branch,"gastos.consultar");return gastos.findAllByIdSucursalOrderByFechaCreacionDesc(branch).stream().map(this::dto).toList();}

    Categoria dto(CategoriaGasto c){return new Categoria(c.getIdCategoriaGasto(),c.getNombre(),c.isActiva());}

    CajaDto.Gasto dto(res.restaurante.restaurante.caja.entidad.Gasto g){return new CajaDto.Gasto(g.getIdGasto(),g.getDescripcion(),g.getMonto(),g.getMetodoPago(),g.getEstado(),g.getIdCategoriaGasto(),g.getIdProveedor(),g.getFechaComprobante(),g.getFechaCreacion(),List.of());}
}
