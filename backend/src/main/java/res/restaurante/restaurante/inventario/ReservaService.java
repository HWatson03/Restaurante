package res.restaurante.restaurante.inventario;

import java.time.Instant;
import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import res.restaurante.restaurante.catalogo.entidad.ProductoCatalogo;
import res.restaurante.restaurante.config.security.JwtUser;
import res.restaurante.restaurante.inventario.entidad.*;
import res.restaurante.restaurante.inventario.repositorio.*;

import static res.restaurante.restaurante.inventario.InventarioDto.*;

@Service
@RequiredArgsConstructor
class ReservaService {
    private final LoteInventarioRepository lotes;
    private final MovimientoInventarioRepository movimientos;
    private final ReservaInventarioRepository reservas;
    private final ExistenciaService existenciaService;

    private static final int MINUTOS_RESERVA=10;

    Reserva reservar(JwtUser actor,Long branch,Long product,ReservaSolicitud request) {
        existenciaService.autorizar(actor,branch,"ventas.cobrar"); ProductoCatalogo p=existenciaService.insumo(branch,product); existenciaService.validarCantidad(p,request.cantidad());
        String key=existenciaService.clave(request.claveIdempotencia()); lotes.bloquearArticulo(branch,product);
        var existing=reservas.findByIdSucursalAndClaveIdempotencia(branch,key);
        if(existing.isPresent()) {
            ReservaInventario old=existing.get();
            if(!old.getIdProducto().equals(product)||old.getCantidad().compareTo(request.cantidad())!=0
                    ||!old.getReferencia().equals(request.referencia().trim()))
                ExistenciaService.conflicto("La Idempotency-Key ya se usó con otro contenido");
            if(old.getEstado().equals("ACTIVA")&&!old.getFechaExpiracion().isAfter(Instant.now())) old.transicionar("VENCIDA");
            return dto(old);
        }
        existenciaService.asegurarSinConteo(branch,product); existenciaService.vencerReservas(branch,product);
        Saldo saldo=existenciaService.saldoInterno(branch,product);
        if(saldo.disponible().compareTo(request.cantidad())<0) ExistenciaService.conflicto("Stock disponible insuficiente para reservar");
        ReservaInventario r=reservas.save(new ReservaInventario(branch,product,request.cantidad(),
                existenciaService.texto(request.referencia(),160,"Referencia"),key,Instant.now().plusSeconds(MINUTOS_RESERVA*60L)));
        return dto(r);
    }

    Reserva liberarReserva(JwtUser actor,Long branch,Long idReserva) {
        existenciaService.autorizar(actor,branch,"ventas.cobrar");
        ReservaInventario r=reservas.findByIdReservaInventarioAndIdSucursal(idReserva,branch).orElseThrow(()->ExistenciaService.noEncontrado("Reserva inexistente"));
        lotes.bloquearArticulo(branch,r.getIdProducto()); existenciaService.asegurarSinConteo(branch,r.getIdProducto());
        if(r.getEstado().equals("ACTIVA")) r.transicionar("LIBERADA");
        return dto(r);
    }

    List<Movimiento> consumirReserva(JwtUser actor,Long branch,Long idReserva,String key) {
        existenciaService.autorizar(actor,branch,"ventas.cobrar");
        ReservaInventario r=reservas.findByIdReservaInventarioAndIdSucursal(idReserva,branch).orElseThrow(()->ExistenciaService.noEncontrado("Reserva inexistente"));
        lotes.bloquearArticulo(branch,r.getIdProducto());
        List<MovimientoInventario> replay=movimientos.findAllByIdSucursalAndIdProductoAndClaveIdempotenciaOrderByIdMovimientoInventario(branch,r.getIdProducto(),existenciaService.clave(key));
        if(!replay.isEmpty()) return existenciaService.validarReintento(replay,"CONSUMO",r.getCantidad(),r.getReferencia(),null);
        if(r.getEstado().equals("CONSUMIDA")) ExistenciaService.conflicto("La reserva ya fue consumida con otra clave de idempotencia");
        if(!r.getEstado().equals("ACTIVA")||!r.getFechaExpiracion().isAfter(Instant.now())) { if(r.getEstado().equals("ACTIVA"))r.transicionar("VENCIDA"); ExistenciaService.conflicto("La reserva ya no está activa"); }
        existenciaService.asegurarSinConteo(branch,r.getIdProducto());
        List<Movimiento> result=existenciaService.retirar(actor,branch,r.getIdProducto(),r.getCantidad(),"CONSUMO",
                r.getReferencia()+"#reserva:"+r.getIdReservaInventario(),"Reserva #"+r.getIdReservaInventario(),existenciaService.clave(key));
        r.transicionar("CONSUMIDA"); return result;
    }

    Reserva dto(ReservaInventario r){return new Reserva(r.getIdReservaInventario(),r.getIdProducto(),r.getCantidad(),r.getEstado(),r.getReferencia(),r.getFechaExpiracion());}
}
