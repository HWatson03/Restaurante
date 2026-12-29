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
class CategoriaService {
    private final CategoriaMenuRepository categorias;
    private final ConsultaCatalogoService consultaCatalogoService;

    List<Categoria> categorias(JwtUser actor, Long idSucursal) {
        consultaCatalogoService.autorizar(actor, idSucursal, "menu.consultar", true);
        return categorias.findAllByIdSucursalAndActivaTrueOrderByNombreAsc(idSucursal).stream().map(this::dto).toList();
    }

    Categoria crearCategoria(JwtUser actor, Long idSucursal, CategoriaSolicitud request) {
        consultaCatalogoService.autorizar(actor, idSucursal, "menu.editar", true);
        String nombre = CatalogoService.texto(request.nombre(), 100, "Nombre de categoría");
        if (categorias.existsByIdSucursalAndNombreIgnoreCaseAndActivaTrue(idSucursal, nombre)) CatalogoService.conflicto("Ya existe una categoría con ese nombre en la sucursal");
        return dto(categorias.save(new CategoriaMenu(idSucursal, nombre, CatalogoService.opcional(request.descripcion(), 240))));
    }

    Categoria editarCategoria(JwtUser actor, Long idSucursal, Long idCategoria, CategoriaSolicitud request) {
        consultaCatalogoService.autorizar(actor, idSucursal, "menu.editar", true);
        CategoriaMenu entity = categoria(idSucursal, idCategoria);
        String nombre = CatalogoService.texto(request.nombre(), 100, "Nombre de categoría");
        if (!entity.getNombre().equalsIgnoreCase(nombre) && categorias.existsByIdSucursalAndNombreIgnoreCaseAndActivaTrue(idSucursal, nombre)) CatalogoService.conflicto("Ya existe una categoría con ese nombre en la sucursal");
        entity.actualizar(nombre, CatalogoService.opcional(request.descripcion(), 240));
        return dto(entity);
    }

    void archivarCategoria(JwtUser actor, Long idSucursal, Long idCategoria) {
        consultaCatalogoService.autorizar(actor, idSucursal, "menu.editar", true);
        categoria(idSucursal, idCategoria).archivar();
    }

    CategoriaMenu categoria(Long branch, Long id) {
        CategoriaMenu c = categorias.findByIdCategoriaMenuAndIdSucursal(id, branch).orElseThrow(() -> CatalogoService.noEncontrado("Categoría inexistente"));
        if (!c.isActiva()) throw CatalogoService.noEncontrado("Categoría archivada"); return c;
    }

    Categoria dto(CategoriaMenu c) { return new Categoria(c.getIdCategoriaMenu(), c.getIdSucursal(), c.getNombre(), c.getDescripcion(), c.isActiva()); }
}
