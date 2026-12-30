package res.restaurante.restaurante.catalogo;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.HttpStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import res.restaurante.restaurante.acceso.AccesoService;
import res.restaurante.restaurante.acceso.repositorio.SucursalRepository;
import res.restaurante.restaurante.catalogo.entidad.*;
import res.restaurante.restaurante.catalogo.repositorio.*;
import res.restaurante.restaurante.config.security.JwtUser;

import static res.restaurante.restaurante.catalogo.CatalogoDto.*;

@Service
@RequiredArgsConstructor
class ConsultaCatalogoService {
    private final ProductoCatalogoRepository productos;
    private final VarianteProductoRepository variantes;
    private final PrecioVarianteRepository precios;
    private final DisponibilidadMenuRepository disponibilidades;
    private final SucursalRepository sucursales;
    private final AccesoService acceso;

    boolean tieneAccesoGlobal(JwtUser actor) {
        return acceso.permisos(actor.userId(), actor.branchId()).contains("roles.administrar");
    }

    void autorizar(JwtUser actor, Long idSucursal, String permiso, boolean permiteAdminGlobal) {
        if (idSucursal == null || idSucursal <= 0) CatalogoService.solicitudInvalida("Sucursal inválida");
        sucursales.findByIdSucursalAndActivaTrue(idSucursal).orElseThrow(() -> CatalogoService.noEncontrado("Sucursal inexistente o inactiva"));
        if (permiteAdminGlobal && tieneAccesoGlobal(actor)) return;
        if (!acceso.permisos(actor.userId(), idSucursal).contains(permiso))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Permiso insuficiente para la sucursal indicada");
    }

    ProductoCatalogo productoVigente(Long branch, Long id) {
        ProductoCatalogo p = productos.findByIdProductoAndIdSucursal(id, branch).orElseThrow(() -> CatalogoService.noEncontrado("Producto inexistente"));
        if (p.isArchivado()) throw CatalogoService.noEncontrado("Producto archivado");
        return p;
    }

    VarianteProducto variante(Long branch, Long idProducto, Long idVariante) {
        productoVigente(branch, idProducto);
        VarianteProducto v = variantes.findByIdVarianteProductoAndIdProducto(idVariante, idProducto).orElseThrow(() -> CatalogoService.noEncontrado("Variante inexistente"));
        if (!v.isActiva()) throw CatalogoService.noEncontrado("Variante archivada");
        return v;
    }

    Producto productoDto(ProductoCatalogo p) {
        List<Variante> vs = variantes.findAllByIdProductoAndActivaTrueOrderByIdVarianteProductoAsc(p.getIdProducto()).stream().map(this::varianteDto).toList();
        boolean agotado = disponibilidades.findByIdProducto(p.getIdProducto()).map(DisponibilidadMenu::isAgotado).orElse(false);
        return new Producto(p.getIdProducto(), p.getIdSucursal(), p.getIdCategoriaMenu(), p.getIdUnidadBase(), p.getNombre(),
                p.getDescripcion(), p.getTipo(), p.isPermiteDevolucion(), p.isPermiteReposicion(), p.isActivo(), p.isArchivado(), agotado, vs, p.getIcono());
    }

    Variante varianteDto(VarianteProducto v) {
        BigDecimal salon = precioVigente(v.getIdVarianteProducto(), "SALON").map(PrecioVariante::getImporte).orElse(null);
        BigDecimal delivery = precioVigente(v.getIdVarianteProducto(), "DELIVERY").map(PrecioVariante::getImporte).orElse(null);
        boolean agotado = disponibilidades.findByIdVarianteProducto(v.getIdVarianteProducto()).map(DisponibilidadMenu::isAgotado).orElse(false);
        return new Variante(v.getIdVarianteProducto(), v.getIdProducto(), v.getNombre(), v.isActiva(), salon, delivery, agotado);
    }

    java.util.Optional<PrecioVariante> precioVigente(Long variante, String canal) {
        return precios.findFirstByIdVarianteProductoAndCanalAndVigenteHastaIsNull(variante, canal);
    }
}
