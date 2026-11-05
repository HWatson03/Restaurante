package res.restaurante.restaurante.catalogo.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.catalogo.entidad.UnidadMedida;
public interface UnidadMedidaRepository extends JpaRepository<UnidadMedida, Long> {
    List<UnidadMedida> findAllByIdSucursalAndActivaTrueOrderByNombreAsc(Long idSucursal);
    Optional<UnidadMedida> findByIdUnidadMedidaAndIdSucursal(Long id, Long idSucursal);
    boolean existsByIdSucursalAndNombreIgnoreCase(Long idSucursal, String nombre);
    boolean existsByIdSucursalAndNombreIgnoreCaseAndActivaTrue(Long idSucursal, String nombre);
    boolean existsByIdSucursalAndSimboloIgnoreCaseAndActivaTrue(Long idSucursal, String simbolo);
}
