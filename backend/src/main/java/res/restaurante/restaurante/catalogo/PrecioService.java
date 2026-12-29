package res.restaurante.restaurante.catalogo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import res.restaurante.restaurante.catalogo.entidad.*;
import res.restaurante.restaurante.catalogo.repositorio.*;
import res.restaurante.restaurante.config.security.JwtUser;

import static res.restaurante.restaurante.catalogo.CatalogoDto.*;

@Service
@RequiredArgsConstructor
class PrecioService {
    private final PrecioVarianteRepository precios;
    private final ConsultaCatalogoService consultaCatalogoService;

    private static final Set<String> CANALES_PRECIO = Set.of("SALON", "DELIVERY");

    Precio cambiarPrecio(JwtUser actor, Long idSucursal, Long idProducto, Long idVariante, PrecioSolicitud request) {
        consultaCatalogoService.autorizar(actor, idSucursal, "menu.precios.editar", true);
        VarianteProducto variante = consultaCatalogoService.variante(idSucursal, idProducto, idVariante);
        String canal = request.canal() == null ? "" : request.canal().trim().toUpperCase();
        BigDecimal importe = request.importe();
        if (!CANALES_PRECIO.contains(canal) || importe == null || importe.signum() < 0 || importe.scale() > 2 || importe.precision() > 12)
            CatalogoService.solicitudInvalida("Canal o importe de precio inválido");
        precios.bloquearCambiosPrecios();
        var vigente = precios.buscarVigenteParaActualizar(idVariante, canal);
        if (vigente.isPresent() && vigente.get().getImporte().compareTo(importe) == 0) return dto(vigente.get());
        Instant ahora = Instant.now();
        vigente.ifPresent(value -> value.cerrar(ahora));
        if (vigente.isPresent()) precios.flush();
        return dto(precios.save(new PrecioVariante(variante.getIdVarianteProducto(), canal, importe)));
    }

    List<Precio> historialPrecios(JwtUser actor, Long idSucursal, Long idProducto, Long idVariante) {
        consultaCatalogoService.autorizar(actor, idSucursal, "menu.precios.editar", true);
        consultaCatalogoService.variante(idSucursal, idProducto, idVariante);
        return precios.findAllByIdVarianteProductoOrderByVigenteDesdeDesc(idVariante).stream().map(this::dto).toList();
    }

    Precio dto(PrecioVariante p) { return new Precio(p.getIdPrecioVariante(), p.getCanal(), p.getImporte(), p.getVigenteDesde(), p.getVigenteHasta()); }
}
