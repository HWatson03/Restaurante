package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.catalogo.entidad.Proveedor;
public interface ProveedorRepository extends JpaRepository<Proveedor, Long> {

    @Query(value = """
            SELECT * FROM proveedores
            WHERE id_sucursal = :idSucursal
              AND activo = TRUE
            ORDER BY nombre ASC
            """, nativeQuery = true)
    List<Proveedor> findAllByIdSucursalAndActivoTrueOrderByNombreAsc(@Param("idSucursal") Long idSucursal);

    @Query(value = "SELECT * FROM proveedores WHERE id_proveedor = :id AND id_sucursal = :idSucursal", nativeQuery = true)
    Optional<Proveedor> findByIdProveedorAndIdSucursal(@Param("id") Long id, @Param("idSucursal") Long idSucursal);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM proveedores
            WHERE id_sucursal = :idSucursal
              AND UPPER(nombre) = UPPER(:nombre))
            """, nativeQuery = true)
    boolean existsByIdSucursalAndNombreIgnoreCase(
            @Param("idSucursal") Long idSucursal,
            @Param("nombre") String nombre);

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM proveedores
            WHERE id_sucursal = :idSucursal
              AND UPPER(nombre) = UPPER(:nombre)
              AND activo = TRUE)
            """, nativeQuery = true)
    boolean existsByIdSucursalAndNombreIgnoreCaseAndActivoTrue(
            @Param("idSucursal") Long idSucursal,
            @Param("nombre") String nombre);
}
