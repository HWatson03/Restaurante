package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.catalogo.entidad.ProductoProveedor;
import res.restaurante.restaurante.catalogo.entidad.ProductoProveedor.IdProductoProveedor;
public interface ProductoProveedorRepository extends JpaRepository<ProductoProveedor, IdProductoProveedor> {

    @Query(value = """
            SELECT * FROM producto_proveedores
            WHERE id_producto = :idProducto
              AND activo = TRUE
            ORDER BY id_proveedor ASC
            """, nativeQuery = true)
    List<ProductoProveedor> findAllById_IdProductoAndActivoTrueOrderById_IdProveedorAsc(
            @Param("idProducto") Long idProducto);

    @Query(value = """
            SELECT * FROM producto_proveedores
            WHERE id_producto = :idProducto
              AND id_proveedor = :idProveedor
            """, nativeQuery = true)
    Optional<ProductoProveedor> findById_IdProductoAndId_IdProveedor(
            @Param("idProducto") Long idProducto,
            @Param("idProveedor") Long idProveedor);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM producto_proveedores
            WHERE id_proveedor = :idProveedor
              AND activo = TRUE)
            """, nativeQuery = true)
    boolean existsById_IdProveedorAndActivoTrue(@Param("idProveedor") Long idProveedor);
}
