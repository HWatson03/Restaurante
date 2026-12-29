package res.restaurante.restaurante.catalogo;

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
class UnidadService {
    private final UnidadMedidaRepository unidades;
    private final ProductoCatalogoRepository productos;
    private final EquivalenciaProductoRepository equivalencias;
    private final ComponenteRecetaRepository componentesReceta;
    private final ConsultaCatalogoService consultaCatalogoService;

    private static final Set<String> TIPOS_UNIDAD = Set.of("UNIDAD", "MASA", "VOLUMEN", "OTRO");

    List<Unidad> unidades(JwtUser actor, Long idSucursal) {
        consultaCatalogoService.autorizar(actor, idSucursal, "catalogos.consultar", true);
        return unidades.findAllByIdSucursalAndActivaTrueOrderByNombreAsc(idSucursal).stream().map(this::dto).toList();
    }

    Unidad crearUnidad(JwtUser actor, Long idSucursal, UnidadSolicitud request) {
        consultaCatalogoService.autorizar(actor, idSucursal, "unidades.administrar", true);
        String nombre = CatalogoService.texto(request.nombre(), 80, "Nombre de unidad");
        String simbolo = CatalogoService.texto(request.simbolo(), 16, "Símbolo de unidad");
        String tipo = request.tipo() == null ? "" : request.tipo().trim().toUpperCase();
        validarUnidad(tipo, request.escala());
        if (unidades.existsByIdSucursalAndNombreIgnoreCaseAndActivaTrue(idSucursal, nombre)
                || unidades.existsByIdSucursalAndSimboloIgnoreCaseAndActivaTrue(idSucursal, simbolo)) CatalogoService.conflicto("Ya existe una unidad con ese nombre o símbolo en la sucursal");
        return dto(unidades.save(new UnidadMedida(idSucursal, nombre, simbolo, tipo, request.escala())));
    }

    Unidad editarUnidad(JwtUser actor, Long idSucursal, Long idUnidad, UnidadSolicitud request) {
        consultaCatalogoService.autorizar(actor, idSucursal, "unidades.administrar", true);
        UnidadMedida entity = unidad(idSucursal, idUnidad);
        String nombre = CatalogoService.texto(request.nombre(), 80, "Nombre de unidad");
        String simbolo = CatalogoService.texto(request.simbolo(), 16, "Símbolo de unidad");
        String tipo = request.tipo() == null ? "" : request.tipo().trim().toUpperCase();
        validarUnidad(tipo, request.escala());
        if ((!entity.getNombre().equalsIgnoreCase(nombre) && unidades.existsByIdSucursalAndNombreIgnoreCaseAndActivaTrue(idSucursal, nombre))
                || (!entity.getSimbolo().equalsIgnoreCase(simbolo) && unidades.existsByIdSucursalAndSimboloIgnoreCaseAndActivaTrue(idSucursal, simbolo))) CatalogoService.conflicto("Ya existe una unidad con ese nombre o símbolo en la sucursal");
        if ((!entity.getTipo().equals(tipo) || entity.getEscala() != request.escala())
                && (productos.existsByIdUnidadBaseAndIdSucursalAndActivoTrueAndArchivadoFalse(idUnidad, idSucursal)
                || componentesReceta.existsByIdUnidadMedida(idUnidad))) CatalogoService.conflicto("No se puede cambiar tipo o precisión de una unidad ya usada por productos o recetas");
        entity.actualizar(nombre, simbolo, tipo, request.escala());
        return dto(entity);
    }

    void archivarUnidad(JwtUser actor, Long idSucursal, Long idUnidad) {
        consultaCatalogoService.autorizar(actor, idSucursal, "unidades.administrar", true);
        UnidadMedida entity = unidad(idSucursal, idUnidad);
        if (productos.existsByIdUnidadBaseAndIdSucursalAndActivoTrueAndArchivadoFalse(idUnidad, idSucursal)
                || equivalencias.existsByIdUnidadPresentacionAndActivaTrue(idUnidad))
            CatalogoService.conflicto("No se puede archivar una unidad en uso por productos o equivalencias activas");
        entity.archivar();
    }

    UnidadMedida unidad(Long branch, Long id) {
        UnidadMedida u = unidades.findByIdUnidadMedidaAndIdSucursal(id, branch).orElseThrow(() -> CatalogoService.noEncontrado("Unidad inexistente"));
        if (!u.isActiva()) throw CatalogoService.noEncontrado("Unidad archivada"); return u;
    }

    Unidad dto(UnidadMedida u) { return new Unidad(u.getIdUnidadMedida(), u.getIdSucursal(), u.getNombre(), u.getSimbolo(), u.getTipo(), u.getEscala(), u.isActiva()); }

    static void validarUnidad(String tipo, int escala) {
        if (!TIPOS_UNIDAD.contains(tipo) || escala < 0 || escala > 6) CatalogoService.solicitudInvalida("Tipo o precisión de unidad inválidos");
    }
}
