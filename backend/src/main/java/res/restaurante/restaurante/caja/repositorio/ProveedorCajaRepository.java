package res.restaurante.restaurante.caja.repositorio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import res.restaurante.restaurante.catalogo.entidad.Proveedor;
public interface ProveedorCajaRepository extends JpaRepository<Proveedor,Long> {

    @Query(value = """
            SELECT EXISTS (SELECT 1 FROM proveedores
            WHERE id_proveedor = :id
              AND id_sucursal = :branch
              AND activo = TRUE)
            """, nativeQuery = true)
    boolean existsByIdProveedorAndIdSucursalAndActivoTrue(@Param("id") Long id, @Param("branch") Long branch);
}
