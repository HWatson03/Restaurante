package res.restaurante.restaurante.caja.repositorio;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.catalogo.entidad.Proveedor;
public interface ProveedorCajaRepository extends JpaRepository<Proveedor,Long> { boolean existsByIdProveedorAndIdSucursalAndActivoTrue(Long id,Long branch); }
