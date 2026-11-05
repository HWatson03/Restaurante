package res.restaurante.restaurante.caja.repositorio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import res.restaurante.restaurante.caja.entidad.CategoriaGasto;
public interface CategoriaGastoRepository extends JpaRepository<CategoriaGasto,Long> {
    Optional<CategoriaGasto> findByIdCategoriaGastoAndIdSucursalAndActivaTrue(Long id,Long branch);
    List<CategoriaGasto> findAllByIdSucursalOrderByNombreAsc(Long branch);
    boolean existsByIdSucursalAndNombreIgnoreCase(Long branch,String name);
}
