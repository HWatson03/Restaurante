package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.catalogo.entidad.Proveedor;
public interface ProveedorRepository extends JpaRepository<Proveedor, Long> {
    List<Proveedor> findAllByIdSucursalAndActivoTrueOrderByNombreAsc(Long idSucursal);
    Optional<Proveedor> findByIdProveedorAndIdSucursal(Long id, Long idSucursal);
    boolean existsByIdSucursalAndNombreIgnoreCase(Long idSucursal, String nombre);
    boolean existsByIdSucursalAndNombreIgnoreCaseAndActivoTrue(Long idSucursal, String nombre);
}
