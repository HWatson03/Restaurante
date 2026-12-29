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
class ProveedorService {
    private final ProveedorRepository proveedores;
    private final ProductoProveedorRepository productoProveedores;
    private final ConsultaCatalogoService consultaCatalogoService;

    List<ProveedorVista> proveedores(JwtUser actor, Long idSucursal) {
        consultaCatalogoService.autorizar(actor, idSucursal, "catalogos.consultar", true);
        return proveedores.findAllByIdSucursalAndActivoTrueOrderByNombreAsc(idSucursal).stream().map(this::dto).toList();
    }

    ProveedorVista crearProveedor(JwtUser actor, Long idSucursal, ProveedorSolicitud request) {
        consultaCatalogoService.autorizar(actor, idSucursal, "proveedores.administrar", true);
        String nombre = CatalogoService.texto(request.nombre(), 140, "Nombre de proveedor");
        if (proveedores.existsByIdSucursalAndNombreIgnoreCaseAndActivoTrue(idSucursal, nombre)) CatalogoService.conflicto("Ya existe un proveedor con ese nombre en la sucursal");
        return dto(proveedores.save(new res.restaurante.restaurante.catalogo.entidad.Proveedor(idSucursal, nombre,
                CatalogoService.opcional(request.contacto(), 160), CatalogoService.opcional(request.telefono(), 40), CatalogoService.opcional(request.notas(), 500))));
    }

    ProveedorVista editarProveedor(JwtUser actor, Long idSucursal, Long idProveedor, ProveedorSolicitud request) {
        consultaCatalogoService.autorizar(actor, idSucursal, "proveedores.administrar", true);
        var entity = proveedor(idSucursal, idProveedor);
        String nombre = CatalogoService.texto(request.nombre(), 140, "Nombre de proveedor");
        if (!entity.getNombre().equalsIgnoreCase(nombre) && proveedores.existsByIdSucursalAndNombreIgnoreCaseAndActivoTrue(idSucursal, nombre)) CatalogoService.conflicto("Ya existe un proveedor con ese nombre en la sucursal");
        entity.actualizar(nombre, CatalogoService.opcional(request.contacto(), 160), CatalogoService.opcional(request.telefono(), 40), CatalogoService.opcional(request.notas(), 500));
        return dto(entity);
    }

    void archivarProveedor(JwtUser actor, Long idSucursal, Long idProveedor) {
        consultaCatalogoService.autorizar(actor, idSucursal, "proveedores.administrar", true);
        var entity = proveedor(idSucursal, idProveedor);
        if (productoProveedores.existsById_IdProveedorAndActivoTrue(idProveedor))
            CatalogoService.conflicto("Quita primero las asociaciones activas de productos con este proveedor");
        entity.archivar();
    }

    ProveedorProducto asignarProveedor(JwtUser actor, Long idSucursal, Long idProducto, ProveedorProductoSolicitud request) {
        consultaCatalogoService.autorizar(actor, idSucursal, "proveedores.administrar", true);
        consultaCatalogoService.productoVigente(idSucursal, idProducto);
        Proveedor proveedor = proveedor(idSucursal, request.idProveedor());
        var entity = productoProveedores.findById_IdProductoAndId_IdProveedor(idProducto, proveedor.getIdProveedor()).orElse(null);
        if (entity != null && entity.isActivo()) CatalogoService.conflicto("El proveedor ya está asignado al producto");
        if (entity != null) entity.actualizar(CatalogoService.opcional(request.referencia(), 100));
        else entity = productoProveedores.save(new ProductoProveedor(idProducto, proveedor.getIdProveedor(), CatalogoService.opcional(request.referencia(), 100)));
        return new ProveedorProducto(proveedor.getIdProveedor(), proveedor.getNombre(), entity.getReferencia());
    }

    List<ProveedorProducto> proveedoresDeProducto(JwtUser actor, Long idSucursal, Long idProducto) {
        consultaCatalogoService.autorizar(actor, idSucursal, "catalogos.consultar", true);
        consultaCatalogoService.productoVigente(idSucursal, idProducto);
        return productoProveedores.findAllById_IdProductoAndActivoTrueOrderById_IdProveedorAsc(idProducto).stream()
                .map(link -> proveedor(idSucursal, link.getId().getIdProveedor()))
                .map(p -> new ProveedorProducto(p.getIdProveedor(), p.getNombre(), productoProveedores
                        .findById_IdProductoAndId_IdProveedor(idProducto, p.getIdProveedor()).orElseThrow().getReferencia())).toList();
    }

    void quitarProveedor(JwtUser actor, Long idSucursal, Long idProducto, Long idProveedor) {
        consultaCatalogoService.autorizar(actor, idSucursal, "proveedores.administrar", true);
        consultaCatalogoService.productoVigente(idSucursal, idProducto);
        productoProveedores.findById_IdProductoAndId_IdProveedor(idProducto, idProveedor)
                .orElseThrow(() -> CatalogoService.noEncontrado("Proveedor no asignado al producto")).archivar();
    }

    Proveedor proveedor(Long branch, Long id) {
        Proveedor p = proveedores.findByIdProveedorAndIdSucursal(id, branch).orElseThrow(() -> CatalogoService.noEncontrado("Proveedor inexistente"));
        if (!p.isActivo()) throw CatalogoService.noEncontrado("Proveedor archivado"); return p;
    }

    ProveedorVista dto(res.restaurante.restaurante.catalogo.entidad.Proveedor p) { return new ProveedorVista(p.getIdProveedor(), p.getIdSucursal(), p.getNombre(), p.getContacto(), p.getTelefono(), p.getNotas(), p.isActivo()); }
}
