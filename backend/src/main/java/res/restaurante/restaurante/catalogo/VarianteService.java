package res.restaurante.restaurante.catalogo;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import res.restaurante.restaurante.catalogo.entidad.*;
import res.restaurante.restaurante.catalogo.repositorio.*;
import res.restaurante.restaurante.config.security.JwtUser;

import static res.restaurante.restaurante.catalogo.CatalogoDto.*;

@Service
@RequiredArgsConstructor
class VarianteService {
    private final VarianteProductoRepository variantes;
    private final DisponibilidadMenuRepository disponibilidades;
    private final ConsultaCatalogoService consultaCatalogoService;

    Variante crearVariante(JwtUser actor, Long idSucursal, Long idProducto, VarianteSolicitud request) {
        consultaCatalogoService.autorizar(actor, idSucursal, "menu.editar", true);
        ProductoCatalogo producto = consultaCatalogoService.productoVigente(idSucursal, idProducto);
        if ("INSUMO".equals(producto.getTipo())) CatalogoService.solicitudInvalida("Los insumos no se venden como variantes de menú");
        String nombre = CatalogoService.texto(request.nombre(), 100, "Nombre de variante");
        if (variantes.existsByIdProductoAndNombreIgnoreCase(idProducto, nombre)) CatalogoService.conflicto("Ya existe una variante con ese nombre");
        return consultaCatalogoService.varianteDto(variantes.save(new VarianteProducto(idProducto, nombre)));
    }

    Variante editarVariante(JwtUser actor, Long idSucursal, Long idProducto, Long idVariante, VarianteSolicitud request) {
        consultaCatalogoService.autorizar(actor, idSucursal, "menu.editar", true);
        var entity = consultaCatalogoService.variante(idSucursal, idProducto, idVariante);
        String nombre = CatalogoService.texto(request.nombre(), 100, "Nombre de variante");
        if (!entity.getNombre().equalsIgnoreCase(nombre) && variantes.existsByIdProductoAndNombreIgnoreCase(idProducto, nombre)) CatalogoService.conflicto("Ya existe una variante con ese nombre");
        entity.actualizar(nombre);
        return consultaCatalogoService.varianteDto(entity);
    }

    void archivarVariante(JwtUser actor, Long idSucursal, Long idProducto, Long idVariante) {
        consultaCatalogoService.autorizar(actor, idSucursal, "menu.editar", true);
        consultaCatalogoService.variante(idSucursal, idProducto, idVariante).archivar();
    }

    void cambiarAgotadoVariante(JwtUser actor, Long idSucursal, Long idProducto, Long idVariante, DisponibilidadSolicitud request) {
        consultaCatalogoService.autorizar(actor, idSucursal, "menu.agotados.editar", false);
        VarianteProducto variante = consultaCatalogoService.variante(idSucursal, idProducto, idVariante);
        disponibilidades.bloquearCambiosDisponibilidad();
        DisponibilidadMenu d = disponibilidades.findByIdVarianteProducto(idVariante).orElseGet(() ->
                disponibilidades.save(new DisponibilidadMenu(null, variante.getIdVarianteProducto(), request.agotado(), CatalogoService.opcional(request.motivo(), 240))));
        if (d.getIdDisponibilidadMenu() != null) d.actualizar(request.agotado(), CatalogoService.opcional(request.motivo(), 240));
    }
}
