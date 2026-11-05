package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.catalogo.entidad.ProductoProveedor;
import res.restaurante.restaurante.catalogo.entidad.ProductoProveedor.IdProductoProveedor;
public interface ProductoProveedorRepository extends JpaRepository<ProductoProveedor, IdProductoProveedor> {
    List<ProductoProveedor> findAllById_IdProductoAndActivoTrueOrderById_IdProveedorAsc(Long idProducto);
    Optional<ProductoProveedor> findById_IdProductoAndId_IdProveedor(Long idProducto, Long idProveedor);
    boolean existsById_IdProveedorAndActivoTrue(Long idProveedor);
}
