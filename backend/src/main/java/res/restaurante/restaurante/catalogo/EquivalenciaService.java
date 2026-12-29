package res.restaurante.restaurante.catalogo;

import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import res.restaurante.restaurante.catalogo.entidad.*;
import res.restaurante.restaurante.catalogo.repositorio.*;
import res.restaurante.restaurante.config.security.JwtUser;

import static res.restaurante.restaurante.catalogo.CatalogoDto.*;

@Service
@RequiredArgsConstructor
class EquivalenciaService {
    private final UnidadMedidaRepository unidades;
    private final EquivalenciaProductoRepository equivalencias;
    private final ConsultaCatalogoService consultaCatalogoService;
    private final UnidadService unidadService;

    List<Equivalencia> equivalencias(JwtUser actor, Long idSucursal, Long idProducto) {
        consultaCatalogoService.autorizar(actor, idSucursal, "unidades.administrar", true);
        ProductoCatalogo producto = consultaCatalogoService.productoVigente(idSucursal, idProducto);
        List<Equivalencia> out = new java.util.ArrayList<>();
        for (EquivalenciaProducto e : equivalencias.findAllByIdProductoAndActivaTrueOrderByIdEquivalenciaProductoAsc(idProducto)) {
            UnidadMedida unidad = unidadService.unidad(idSucursal, e.getIdUnidadPresentacion());
            out.add(new Equivalencia(e.getIdEquivalenciaProducto(), producto.getIdProducto(), unidad.getIdUnidadMedida(),
                    unidad.getNombre(), unidad.getSimbolo(), e.getFactorBase(), e.getDescripcion()));
        }
        return List.copyOf(out);
    }

    Equivalencia crearEquivalencia(JwtUser actor, Long idSucursal, Long idProducto, EquivalenciaSolicitud request) {
        consultaCatalogoService.autorizar(actor, idSucursal, "unidades.administrar", true);
        ProductoCatalogo producto = consultaCatalogoService.productoVigente(idSucursal, idProducto);
        if (producto.getIdUnidadBase() == null) CatalogoService.solicitudInvalida("El producto no tiene unidad base configurada");
        UnidadMedida base = unidadService.unidad(idSucursal, producto.getIdUnidadBase());
        UnidadMedida presentacion = unidadService.unidad(idSucursal, request.idUnidadPresentacion());
        if (base.getIdUnidadMedida().equals(presentacion.getIdUnidadMedida())) CatalogoService.solicitudInvalida("La equivalencia de la unidad base ya es uno y no se registra");
        if (!base.getTipo().equals(presentacion.getTipo())) CatalogoService.solicitudInvalida("La unidad de presentación debe ser compatible con la unidad base");
        if (request.factorBase() == null || request.factorBase().signum() <= 0 || request.factorBase().scale() > 6 || request.factorBase().precision() > 18)
            CatalogoService.solicitudInvalida("El factor de conversión debe ser positivo y tener hasta seis decimales");
        if (equivalencias.findAllByIdProductoAndActivaTrueOrderByIdEquivalenciaProductoAsc(idProducto).stream()
                .anyMatch(e -> e.getIdUnidadPresentacion().equals(request.idUnidadPresentacion()))) CatalogoService.conflicto("Ya existe una equivalencia activa para esa presentación");
        EquivalenciaProducto e = equivalencias.save(new EquivalenciaProducto(idProducto, request.idUnidadPresentacion(),
                request.factorBase(), CatalogoService.opcional(request.descripcion(), 160)));
        return new Equivalencia(e.getIdEquivalenciaProducto(), idProducto, presentacion.getIdUnidadMedida(),
                presentacion.getNombre(), presentacion.getSimbolo(), e.getFactorBase(), e.getDescripcion());
    }

    void archivarEquivalencia(JwtUser actor, Long idSucursal, Long idProducto, Long idEquivalencia) {
        consultaCatalogoService.autorizar(actor, idSucursal, "unidades.administrar", true);
        consultaCatalogoService.productoVigente(idSucursal, idProducto);
        equivalencias.findByIdEquivalenciaProductoAndIdProducto(idEquivalencia, idProducto)
                .orElseThrow(() -> CatalogoService.noEncontrado("Equivalencia inexistente")).archivar();
    }
}
